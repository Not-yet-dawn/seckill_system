package com.wsj.seckill.stock.service;

import com.wsj.seckill.common.util.RedisKeyUtil;
import com.wsj.seckill.stock.entity.Stock;
import com.wsj.seckill.stock.mapper.StockMapper;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RBloomFilter;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.Async;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicInteger;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * 增强的热点数据预热服务：
 * 1. 系统启动时预热所有SKU数据
 * 2. 智能预取基于访问模式
 * 3. 主动缓存刷新在过期前
 * 4. 缓存命中率监控和反应式预热
 * 5. 自动包含新产品到预热过程
 */
@Slf4j
@Service
public class WarmUpService {

    @Autowired
    private StockMapper stockMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private RBloomFilter<String> skuBloomFilter;

    // 缓存访问统计
    private final ConcurrentHashMap<String, AtomicLong> accessCount = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, LocalDateTime> lastAccessTime = new ConcurrentHashMap<>();
    private final AtomicLong totalCacheHits = new AtomicLong(0);
    private final AtomicLong totalCacheMisses = new AtomicLong(0);
    
    // 热点数据阈值
    private static final int HOT_DATA_ACCESS_THRESHOLD = 100;
    private static final double CACHE_HIT_RATIO_THRESHOLD = 0.95;
    private static final int CACHE_REFRESH_HOURS = 20; // 在24小时过期前4小时刷新
    
    // 预热状态跟踪
    private volatile boolean warmUpCompleted = false;
    private final AtomicInteger currentWarmUpBatch = new AtomicInteger(0);

    @PostConstruct
    public void warmUp() {
        try {
            long startTime = System.currentTimeMillis();
            log.info("开始增强预热热点数据 - {}", LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME));

            // 1. 查询所有 SKU ID
            List<String> skuIds = stockMapper.getAllSkuIds();
            log.info("共查询到 {} 个 SKU ID", skuIds.size());

            // 2. 批量预热布隆过滤器
            warmUpBloomFilter(skuIds);

            // 3. 批量预热 Redis 库存数据
            warmUpRedisStock(skuIds);

            // 4. 初始化访问统计
            initializeAccessStats(skuIds);

            long endTime = System.currentTimeMillis();
            warmUpCompleted = true;
            log.info("增强预热完成，耗时: {} ms, 预热SKU数量: {}", (endTime - startTime), skuIds.size());
            
            // 5. 启动后台监控任务
            startBackgroundMonitoring();
            
        } catch (Exception e) {
            log.error("预热热点数据时发生异常", e);
            warmUpCompleted = false;
        }
    }

    /**
     * 批量预热布隆过滤器
     */
    private void warmUpBloomFilter(List<String> skuIds) {
        int addedCount = 0;
        int batchSize = 1000;
        
        for (int i = 0; i < skuIds.size(); i += batchSize) {
            int endIndex = Math.min(i + batchSize, skuIds.size());
            List<String> batch = skuIds.subList(i, endIndex);
            
            for (String skuId : batch) {
                if (!skuBloomFilter.contains(skuId)) {
                    skuBloomFilter.add(skuId);
                    addedCount++;
                }
            }
            
            currentWarmUpBatch.set(i / batchSize + 1);
            if (i % (batchSize * 10) == 0) {
                log.info("布隆过滤器预热进度: {}/{} 批次", currentWarmUpBatch.get(), (skuIds.size() + batchSize - 1) / batchSize);
            }
        }
        
        log.info("布隆过滤器预热完成，新增 {} 个 SKU ID", addedCount);
    }

    /**
     * 批量预热 Redis 库存数据
     */
    private void warmUpRedisStock(List<String> skuIds) {
        int successCount = 0;
        int batchSize = 500;
        
        for (int i = 0; i < skuIds.size(); i += batchSize) {
            int endIndex = Math.min(i + batchSize, skuIds.size());
            List<String> batch = skuIds.subList(i, endIndex);
            
            for (String skuId : batch) {
                try {
                    Stock stock = stockMapper.selectById(Long.valueOf(skuId));
                    if (stock != null) {
                        String stockKey = RedisKeyUtil.getSkuStockKey(skuId);
                        // 设置24小时过期时间，支持主动刷新
                        stringRedisTemplate.opsForValue().set(stockKey, String.valueOf(stock.getAvailable()), 24, TimeUnit.HOURS);
                        
                        // 同时预热冻结库存
                        String frozenKey = RedisKeyUtil.getSkuFrozenStockKey(skuId);
                        stringRedisTemplate.opsForValue().set(frozenKey, String.valueOf(stock.getFrozen()), 24, TimeUnit.HOURS);
                        
                        successCount++;
                    }
                } catch (Exception e) {
                    log.warn("预热SKU {} 失败: {}", skuId, e.getMessage());
                }
            }
            
            if (i % (batchSize * 10) == 0) {
                log.info("Redis库存预热进度: {}/{}", i + batch.size(), skuIds.size());
            }
        }
        
        log.info("Redis 库存预热完成，成功预热 {} 个 SKU", successCount);
    }

    /**
     * 初始化访问统计
     */
    private void initializeAccessStats(List<String> skuIds) {
        for (String skuId : skuIds) {
            accessCount.put(skuId, new AtomicLong(0));
            lastAccessTime.put(skuId, LocalDateTime.now());
        }
        log.info("访问统计初始化完成，跟踪 {} 个 SKU", skuIds.size());
    }

    /**
     * 启动后台监控任务
     */
    private void startBackgroundMonitoring() {
        log.info("启动缓存监控和智能预热后台任务");
    }

    /**
     * 记录缓存访问（由其他服务调用）
     */
    public void recordCacheAccess(String skuId, boolean isHit) {
        if (isHit) {
            totalCacheHits.incrementAndGet();
            accessCount.computeIfAbsent(skuId, k -> new AtomicLong(0)).incrementAndGet();
            lastAccessTime.put(skuId, LocalDateTime.now());
        } else {
            totalCacheMisses.incrementAndGet();
            // 缓存未命中时触发异步预热
            asyncWarmUpSingleSku(skuId);
        }
    }

    /**
     * 异步预热单个SKU
     */
    @Async
    public void asyncWarmUpSingleSku(String skuId) {
        try {
            if (!skuBloomFilter.contains(skuId)) {
                // 新产品，添加到布隆过滤器
                skuBloomFilter.add(skuId);
                log.info("新产品 {} 已添加到布隆过滤器", skuId);
            }
            
            Stock stock = stockMapper.selectById(Long.valueOf(skuId));
            if (stock != null) {
                String stockKey = RedisKeyUtil.getSkuStockKey(skuId);
                stringRedisTemplate.opsForValue().set(stockKey, String.valueOf(stock.getAvailable()), 24, TimeUnit.HOURS);
                
                String frozenKey = RedisKeyUtil.getSkuFrozenStockKey(skuId);
                stringRedisTemplate.opsForValue().set(frozenKey, String.valueOf(stock.getFrozen()), 24, TimeUnit.HOURS);
                
                log.debug("异步预热SKU {} 完成", skuId);
            }
        } catch (Exception e) {
            log.warn("异步预热SKU {} 失败: {}", skuId, e.getMessage());
        }
    }

    /**
     * 定时检查缓存命中率并触发预热 (每5分钟执行一次)
     */
    @Scheduled(fixedRate = 300000) // 5分钟
    public void monitorCacheHitRatio() {
        if (!warmUpCompleted) {
            return;
        }
        
        try {
            long hits = totalCacheHits.get();
            long misses = totalCacheMisses.get();
            long total = hits + misses;
            
            if (total > 0) {
                double hitRatio = (double) hits / total;
                log.info("缓存命中率监控 - 命中: {}, 未命中: {}, 命中率: {:.2%}", hits, misses, hitRatio);
                
                if (hitRatio < CACHE_HIT_RATIO_THRESHOLD) {
                    log.warn("缓存命中率 {:.2%} 低于阈值 {:.2%}，触发热点数据预热", hitRatio, CACHE_HIT_RATIO_THRESHOLD);
                    warmUpHotData();
                }
            }
        } catch (Exception e) {
            log.error("监控缓存命中率时发生异常", e);
        }
    }

    /**
     * 主动刷新即将过期的缓存 (每小时执行一次)
     */
    @Scheduled(fixedRate = 3600000) // 1小时
    public void proactiveRefreshCache() {
        if (!warmUpCompleted) {
            return;
        }
        
        try {
            log.info("开始主动刷新即将过期的缓存");
            int refreshCount = 0;
            
            // 获取所有热点数据
            Set<String> hotSkus = getHotSkus();
            
            for (String skuId : hotSkus) {
                String stockKey = RedisKeyUtil.getSkuStockKey(skuId);
                Long ttl = stringRedisTemplate.getExpire(stockKey, TimeUnit.HOURS);
                
                // 如果TTL小于4小时，主动刷新
                if (ttl != null && ttl < 4 && ttl > 0) {
                    asyncWarmUpSingleSku(skuId);
                    refreshCount++;
                }
            }
            
            log.info("主动刷新完成，刷新了 {} 个即将过期的缓存", refreshCount);
        } catch (Exception e) {
            log.error("主动刷新缓存时发生异常", e);
        }
    }

    /**
     * 检查并预热新产品 (每30分钟执行一次)
     */
    @Scheduled(fixedRate = 1800000) // 30分钟
    public void checkAndWarmUpNewProducts() {
        if (!warmUpCompleted) {
            return;
        }
        
        try {
            List<String> currentSkuIds = stockMapper.getAllSkuIds();
            int newProductCount = 0;
            
            for (String skuId : currentSkuIds) {
                if (!skuBloomFilter.contains(skuId)) {
                    // 发现新产品
                    asyncWarmUpSingleSku(skuId);
                    accessCount.put(skuId, new AtomicLong(0));
                    lastAccessTime.put(skuId, LocalDateTime.now());
                    newProductCount++;
                }
            }
            
            if (newProductCount > 0) {
                log.info("发现并预热了 {} 个新产品", newProductCount);
            }
        } catch (Exception e) {
            log.error("检查新产品时发生异常", e);
        }
    }

    /**
     * 预热热点数据
     */
    private void warmUpHotData() {
        try {
            Set<String> hotSkus = getHotSkus();
            log.info("开始预热 {} 个热点SKU", hotSkus.size());
            
            for (String skuId : hotSkus) {
                asyncWarmUpSingleSku(skuId);
            }
        } catch (Exception e) {
            log.error("预热热点数据时发生异常", e);
        }
    }

    /**
     * 获取热点SKU列表
     */
    private Set<String> getHotSkus() {
        Set<String> hotSkus = ConcurrentHashMap.newKeySet();
        
        accessCount.forEach((skuId, count) -> {
            if (count.get() >= HOT_DATA_ACCESS_THRESHOLD) {
                hotSkus.add(skuId);
            }
        });
        
        return hotSkus;
    }

    /**
     * 获取缓存统计信息
     */
    public String getCacheStats() {
        long hits = totalCacheHits.get();
        long misses = totalCacheMisses.get();
        long total = hits + misses;
        double hitRatio = total > 0 ? (double) hits / total : 0.0;
        
        return String.format("缓存统计 - 总请求: %d, 命中: %d, 未命中: %d, 命中率: %.2%%", 
                           total, hits, misses, hitRatio * 100);
    }

    /**
     * 重置缓存统计
     */
    public void resetCacheStats() {
        totalCacheHits.set(0);
        totalCacheMisses.set(0);
        log.info("缓存统计已重置");
    }

    @PreDestroy
    public void shutdown() {
        log.info("WarmUpService 正在关闭，当前缓存统计: {}", getCacheStats());
    }
}