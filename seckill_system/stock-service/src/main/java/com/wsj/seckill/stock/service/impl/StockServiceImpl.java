package com.wsj.seckill.stock.service.impl;

import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.common.dto.StockDTO;
import com.wsj.seckill.stock.entity.SeckillCompensation;
import com.wsj.seckill.stock.entity.Stock;
import com.wsj.seckill.stock.entity.StockOperationLog;
import com.wsj.seckill.common.exception.BusinessException;
import com.wsj.seckill.common.util.RedisKeyUtil;
import com.wsj.seckill.stock.mapper.SeckillCompensationMapper;
import com.wsj.seckill.stock.mapper.StockMapper;
import com.wsj.seckill.stock.mapper.StockOperationLogMapper;
import com.wsj.seckill.stock.service.StockService;
import com.wsj.seckill.common.util.SnowflakeIdUtil;
import org.apache.ibatis.session.SqlSessionFactory;
import org.redisson.api.RAtomicLong;
import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import lombok.extern.slf4j.Slf4j;
import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import javax.management.MBeanServer;
import javax.management.ObjectName;
import java.lang.management.ManagementFactory;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 库存服务实现：deductStock (MyBatis StockMapper.updateWithLock 乐观锁扣减,
 * 插入 StockOperationLogMapper.insertLog - 依赖 uk_stocklog_order_sku 幂等),
 * rollbackStock (RAtomicLong.incrementAndGet 回滚)
 */
@Service
@Slf4j
public class StockServiceImpl implements StockService {

    private final StockMapper stockMapper;
    private final StockOperationLogMapper stockOperationLogMapper;
    private final SeckillCompensationMapper compensationMapper;
    private final RedissonClient redissonClient;
    private final StringRedisTemplate redisTemplate;
    private final RBloomFilter<String> bloomFilter;
    private final SnowflakeIdUtil stockSnowflakeIdUtil;
    private final SqlSessionFactory sqlSessionFactory;
    private final MBeanServer mBeanServer = ManagementFactory.getPlatformMBeanServer();
    
    // 本地缓存优化：maximumSize=10000, expireAfterWrite=100ms
    // 高频访问场景下减少 Redis 访问，提升 QPS
    private final Cache<Long, Integer> stockCountCache = Caffeine.newBuilder()
            .expireAfterWrite(100, TimeUnit.MILLISECONDS)
            .maximumSize(10000)
            .build();
    
    @Autowired
    @Lazy
    private StockServiceImpl self;
    
    public StockServiceImpl(StockMapper stockMapper, 
                          StockOperationLogMapper stockOperationLogMapper, 
                          SeckillCompensationMapper compensationMapper,
                          RedissonClient redissonClient,
                          StringRedisTemplate redisTemplate,
                          RBloomFilter<String> bloomFilter,
                          @Qualifier("stockSnowflakeIdUtil") SnowflakeIdUtil stockSnowflakeIdUtil,
                          SqlSessionFactory sqlSessionFactory) {
        this.stockMapper = stockMapper;
        this.stockOperationLogMapper = stockOperationLogMapper;
        this.compensationMapper = compensationMapper;
        this.redissonClient = redissonClient;
        this.redisTemplate = redisTemplate;
        this.bloomFilter = bloomFilter;
        this.stockSnowflakeIdUtil = stockSnowflakeIdUtil;
        this.sqlSessionFactory = sqlSessionFactory;
    }

    @Override
    @SentinelResource(value = "deductStock", 
        blockHandler = "deductStockBlockHandler", 
        fallback = "deductStockFallback")
    public boolean deductStock(StockDTO stockDTO) {
        // 1. 布隆过滤器判断 SKU 是否存在，如果不存在直接拒绝
        if (!bloomFilter.contains(String.valueOf(stockDTO.getSkuId()))) {
            log.warn("SKU: {} 不存在于布隆过滤器中，拒绝请求", stockDTO.getSkuId());
            throw new BusinessException("商品不存在");
        }

        // 2. 检查幂等性
        String dedupKey = RedisKeyUtil.getDedupKey(stockDTO.getOrderNo(), String.valueOf(stockDTO.getSkuId()));
        Boolean isAbsent = redisTemplate.opsForValue().setIfAbsent(dedupKey, "1", Duration.ofHours(1));
        if (isAbsent == null || !isAbsent) {
            log.warn("重复请求，订单号: {}, SKU: {}", stockDTO.getOrderNo(), stockDTO.getSkuId());
            return false;
        }

        // 3. 数据库原子扣减库存 (移除乐观锁重试)
        int updateResult = stockMapper.deductStockWithoutVersion(
            Long.valueOf(stockDTO.getSkuId()), 
            stockDTO.getStockCount()
        );
        
        if (updateResult > 0) {
            // 4. 记录库存操作日志
            StockOperationLog logEntry = new StockOperationLog();
            logEntry.setId(stockSnowflakeIdUtil.nextId());
            StringBuilder bizRefId = new StringBuilder(48);
            bizRefId.append("order_").append(stockDTO.getOrderNo()).append("_").append(stockDTO.getSkuId());
            logEntry.setBizRefId(bizRefId.toString());
            logEntry.setOrderNo(Long.valueOf(stockDTO.getOrderNo()));
            logEntry.setSkuId(Long.valueOf(stockDTO.getSkuId()));
            logEntry.setAmount(stockDTO.getStockCount());
            logEntry.setOperation(1); // 扣减
            logEntry.setSource(1); // 下单
            logEntry.setCreateTime(LocalDateTime.now());
            stockOperationLogMapper.insert(logEntry);

            if (log.isDebugEnabled()) {
            log.debug("扣减库存成功，订单号: {}, SKU: {}, 数量: {}", stockDTO.getOrderNo(), stockDTO.getSkuId(), stockDTO.getStockCount());
        }
            return true;
        } else {
            // 失败时清理幂等标记
            redisTemplate.delete(dedupKey);
            log.warn("扣减库存失败（库存不足），订单号: {}, SKU: {}", stockDTO.getOrderNo(), stockDTO.getSkuId());
            throw new BusinessException("库存不足");
        }
    }

    public boolean deductStock(OrderDTO orderDTO) {
        StockDTO stockDTO = new StockDTO();
        stockDTO.setSkuId(Long.valueOf(orderDTO.getSkuId()));
        stockDTO.setStockCount(orderDTO.getQuantity());
        stockDTO.setOrderNo(orderDTO.getOrderNo());
        return deductStock(stockDTO);
    }

    @Override
    public void rollbackStock(String skuId, int amount) {
        // 1. 先查询当前库存信息
        Stock stock = stockMapper.selectById(skuId);
        if (stock == null) {
            log.warn("SKU不存在，回滚库存失败: skuId={}, amount={}", skuId, amount);
            throw new BusinessException("商品不存在");
        }
        
        // 2. 使用乐观锁回滚库存
        int updateResult = stockMapper.rollbackStockWithOptimisticLock(
            Long.valueOf(skuId), 
            stock.getVersion(), 
            amount
        );
        
        if (updateResult <= 0) {
            log.warn("回滚库存失败，SKU: {}, 数量: {}", skuId, amount);
            throw new BusinessException("回滚库存失败");
        }
        
        log.info("回滚库存成功: skuId={}, amount={}", skuId, amount);
    }
    
    /**
     * 冻结库存（下单阶段）
     * 优化：移除乐观锁重试，改为直接利用数据库行锁进行原子更新
     * @param skuId SKU ID
     * @param quantity 冻结数量
     * @param orderNo 订单号
     * @return 是否成功
     */
    @Override
    public boolean freezeStock(String skuId, int quantity, String orderNo) {
        // 1. 检查幂等性
        String dedupKey = "seckill:stock:freeze:dedup:" + orderNo;
        Boolean isAbsent = redisTemplate.opsForValue().setIfAbsent(dedupKey, "1", Duration.ofHours(1));
        if (isAbsent == null || !isAbsent) {
            log.warn("重复的冻结请求，订单号: {}, SKU: {}", orderNo, skuId);
            return true;
        }

        try {
            boolean success = self.doFreezeStock(skuId, quantity, orderNo);
            if (!success) {
                // 冻结失败清理幂等标记
                redisTemplate.delete(dedupKey);
            }
            return success;
        } catch (BusinessException e) {
            redisTemplate.delete(dedupKey);
            throw e;
        } catch (Exception e) {
            redisTemplate.delete(dedupKey);
            log.error("冻结库存异常，订单号: {}, SKU: {}", orderNo, skuId, e);
            throw new BusinessException("系统异常");
        }
    }

    public boolean doFreezeStock(String skuId, int quantity, String orderNo) {
        // 直接利用数据库行锁原子扣减，不需要先查后改
        int updateResult = stockMapper.freezeStockWithoutVersion(
            Long.valueOf(skuId), 
            quantity
        );
        
        if (updateResult > 0) {
            // 2. 记录库存操作日志
            StockOperationLog logEntry = new StockOperationLog();
            logEntry.setId(stockSnowflakeIdUtil.nextId());
            logEntry.setBizRefId("freeze_" + orderNo);
            logEntry.setOrderNo(Long.valueOf(orderNo));
            logEntry.setSkuId(Long.valueOf(skuId));
            logEntry.setAmount(quantity);
            logEntry.setOperation(3); // 冻结
            logEntry.setSource(1); // 下单
            logEntry.setCreateTime(LocalDateTime.now());
            stockOperationLogMapper.insert(logEntry);

            if (log.isDebugEnabled()) {
            log.debug("冻结库存成功，订单号: {}, SKU: {}, 数量: {}", orderNo, skuId, quantity);
        }
            return true;
        }
        
        log.warn("冻结库存失败（库存不足），订单号: {}, SKU: {}", orderNo, skuId);
        return false;
    }
    
    /**
     * 扣减冻结库存（支付成功时）
     * @param skuId SKU ID
     * @param quantity 扣减数量
     * @param orderNo 订单号
     * @return 是否成功
     */
    @Override
    public boolean deductFrozenStock(String skuId, int quantity, String orderNo) {
        // 1. 检查幂等性
        String dedupKey = "seckill:stock:deduct:dedup:" + orderNo;
        Boolean isAbsent = redisTemplate.opsForValue().setIfAbsent(dedupKey, "1", Duration.ofHours(1));
        if (isAbsent == null || !isAbsent) {
            log.warn("重复的扣减冻结库存请求，订单号: {}, SKU: {}", orderNo, skuId);
            return true;
        }

        try {
            boolean success = self.doDeductFrozenStock(skuId, quantity, orderNo);
            if (!success) {
                redisTemplate.delete(dedupKey);
            }
            return success;
        } catch (BusinessException e) {
            redisTemplate.delete(dedupKey);
            throw e;
        } catch (Exception e) {
            redisTemplate.delete(dedupKey);
            log.error("扣减冻结库存异常，订单号: {}, SKU: {}", orderNo, skuId, e);
            throw new BusinessException("系统异常");
        }
    }

    public boolean doDeductFrozenStock(String skuId, int quantity, String orderNo) {
        // 直接利用数据库行锁原子扣减
        int updateResult = stockMapper.deductFrozenStockWithoutVersion(
            Long.valueOf(skuId), 
            quantity
        );
        
        if (updateResult > 0) {
            // 2. 记录库存操作日志
            StockOperationLog logEntry = new StockOperationLog();
            logEntry.setId(stockSnowflakeIdUtil.nextId());
            logEntry.setBizRefId("deduct_frozen_" + orderNo);
            logEntry.setOrderNo(Long.valueOf(orderNo));
            logEntry.setSkuId(Long.valueOf(skuId));
            logEntry.setAmount(quantity);
            logEntry.setOperation(2); // 2-扣减冻结库存 (对应支付成功)
            logEntry.setSource(2); // 支付
            logEntry.setCreateTime(LocalDateTime.now());
            stockOperationLogMapper.insert(logEntry);

            if (log.isDebugEnabled()) {
            log.debug("扣减冻结库存成功，订单号: {}, SKU: {}, 数量: {}", orderNo, skuId, quantity);
        }
            return true;
        }
        
        log.warn("扣减冻还库存失败（冻结库存不足），订单号: {}, SKU: {}", orderNo, skuId);
        return false;
    }
    
    /**
     * 回滚冻结库存（订单取消时）
     * @param skuId SKU ID
     * @param quantity 回滚数量
     * @param orderNo 订单号
     * @return 是否成功
     */
    @Override
    public boolean rollbackFrozenStock(String skuId, int quantity, String orderNo) {
        // 1. 检查幂等性
        String dedupKey = "seckill:stock:rollback:dedup:" + orderNo;
        Boolean isAbsent = redisTemplate.opsForValue().setIfAbsent(dedupKey, "1", Duration.ofHours(1));
        if (isAbsent == null || !isAbsent) {
            log.warn("重复的库存回滚请求，订单号: {}, SKU: {}", orderNo, skuId);
            return true;
        }

        try {
            boolean success = self.doRollbackFrozenStock(skuId, quantity, orderNo);
            if (!success) {
                redisTemplate.delete(dedupKey);
            }
            return success;
        } catch (BusinessException e) {
            redisTemplate.delete(dedupKey);
            throw e;
        } catch (Exception e) {
            redisTemplate.delete(dedupKey);
            log.error("回滚库存异常，订单号: {}, SKU: {}", orderNo, skuId, e);
            throw new BusinessException("系统异常");
        }
    }

    public boolean doRollbackFrozenStock(String skuId, int quantity, String orderNo) {
        // 直接利用数据库行锁原子更新
        int updateResult = stockMapper.rollbackFrozenStockWithoutVersion(
            Long.valueOf(skuId), 
            quantity
        );
        
        if (updateResult > 0) {
            // 2. 记录库存操作日志
            StockOperationLog logEntry = new StockOperationLog();
            logEntry.setId(stockSnowflakeIdUtil.nextId());
            logEntry.setBizRefId("rollback_frozen_" + orderNo);
            logEntry.setOrderNo(Long.valueOf(orderNo));
            logEntry.setSkuId(Long.valueOf(skuId));
            logEntry.setAmount(quantity);
            logEntry.setOperation(4); // 4-回退
            logEntry.setSource(3); // 取消/超时
            logEntry.setCreateTime(LocalDateTime.now());
            stockOperationLogMapper.insert(logEntry);

            // 3. 回滚 Redis 中的库存
            String stockKey = RedisKeyUtil.getSkuStockKey(skuId);
            RAtomicLong atomicLong = redissonClient.getAtomicLong(stockKey);
            if (atomicLong.isExists()) {
                long newStock = atomicLong.addAndGet(quantity);
                log.info("回滚 Redis 库存成功，SKU: {}, 增加数量: {}, 剩余库存: {}, 订单号: {}", skuId, quantity, newStock, orderNo);
            }

            log.info("回滚冻结库存成功，订单号: {}, SKU: {}, 数量: {}", orderNo, skuId, quantity);
            return true;
        }
        
        log.warn("回滚冻结库存失败（冻结库存不足），订单号: {}, SKU: {}", orderNo, skuId);
        return false;
    }

    @Override
    public void freezeStockBatch(List<OrderDTO> orderDTOList) {
        if (orderDTOList == null || orderDTOList.isEmpty()) {
            return;
        }

        long startTime = System.currentTimeMillis();
        boolean hasError = false;

        try {
            // 记录连接池状态
            logConnectionPoolStatus("freezeStockBatch-start");

            // 优化：单条记录处理
            if (orderDTOList.size() == 1) {
                OrderDTO orderDTO = orderDTOList.get(0);
                
                // 0. 幂等性检查 (使用 StringRedisTemplate 代替 Redisson，性能更高)
                String dedupKey = "seckill:stock:freeze:dedup:" + orderDTO.getOrderNo();
                Boolean isAbsent = redisTemplate.opsForValue().setIfAbsent(dedupKey, "1", Duration.ofHours(1));
                if (isAbsent == null || !isAbsent) {
                    log.warn("重复的冻结请求（Batch-Single），订单号: {}", orderDTO.getOrderNo());
                    return;
                }

                try {
                    // 1. 冻结库存
                    int updated = stockMapper.freezeStockWithoutVersion(Long.valueOf(orderDTO.getSkuId()), orderDTO.getQuantity());
                    
                    if (updated > 0) {
                        // 2. 记录明细日志
                        StockOperationLog logEntry = new StockOperationLog();
                        logEntry.setId(stockSnowflakeIdUtil.nextId());
                        logEntry.setBizRefId("freeze_" + orderDTO.getOrderNo());
                        logEntry.setOrderNo(Long.valueOf(orderDTO.getOrderNo()));
                        logEntry.setSkuId(Long.valueOf(orderDTO.getSkuId()));
                        logEntry.setAmount(orderDTO.getQuantity());
                        logEntry.setOperation(3); // 冻结
                        logEntry.setSource(1); // 下单
                        logEntry.setCreateTime(LocalDateTime.now());
                        stockOperationLogMapper.insert(logEntry);
                    } else {
                        // 失败清理幂等标记
                        redisTemplate.delete(dedupKey);
                        log.warn("冻结库存失败（库存不足），订单号: {}", orderDTO.getOrderNo());
                        hasError = true;
                    }
                    return;
                } catch (Exception e) {
                    hasError = true;
                    redisTemplate.delete(dedupKey);
                    // 检查是否是主键冲突 (Duplicate entry)
                    String message = e.getMessage();
                    if (message != null && (message.contains("Duplicate entry") || message.contains("PRIMARY"))) {
                        log.warn("冻结库存记录已存在，订单号: {}", orderDTO.getOrderNo());
                        return;
                    }
                    log.error("冻结库存异常，订单号: {}", orderDTO.getOrderNo(), e);
                    throw new BusinessException("冻结库存失败");
                }
            }

            try (org.apache.ibatis.session.SqlSession sqlSession = sqlSessionFactory.openSession(org.apache.ibatis.session.ExecutorType.BATCH, false)) {
                StockMapper mapper = sqlSession.getMapper(StockMapper.class);
                
                // 1. 按 SKU 聚合冻结数量，减少数据库更新次数
                java.util.Map<Long, Integer> skuQuantityMap = new java.util.HashMap<>();
                for (OrderDTO orderDTO : orderDTOList) {
                    Long skuId = Long.valueOf(orderDTO.getSkuId());
                    skuQuantityMap.put(skuId, skuQuantityMap.getOrDefault(skuId, 0) + orderDTO.getQuantity());
                }

                // 2. 执行聚合后的库存冻结
                for (java.util.Map.Entry<Long, Integer> entry : skuQuantityMap.entrySet()) {
                    mapper.freezeStockWithoutVersion(entry.getKey(), entry.getValue());
                }

                // 3. 批量记录明细日志
                LocalDateTime now = LocalDateTime.now();
                List<StockOperationLog> logEntries = new ArrayList<>(orderDTOList.size());
                for (OrderDTO orderDTO : orderDTOList) {
                    StockOperationLog logEntry = new StockOperationLog();
                    logEntry.setId(stockSnowflakeIdUtil.nextId());
                    logEntry.setBizRefId("freeze_" + orderDTO.getOrderNo());
                    logEntry.setOrderNo(Long.valueOf(orderDTO.getOrderNo()));
                    logEntry.setSkuId(Long.valueOf(orderDTO.getSkuId()));
                    logEntry.setAmount(orderDTO.getQuantity());
                    logEntry.setOperation(3); // 冻结
                    logEntry.setSource(1); // 下单
                    logEntry.setCreateTime(now);
                    logEntries.add(logEntry);
                }
                if (!logEntries.isEmpty()) {
                    stockOperationLogMapper.insertBatch(logEntries);
                }

                sqlSession.commit();
                
                // 4. 批量设置幂等标记 (使用 Redis Pipelining 提升性能)
                redisTemplate.executePipelined((org.springframework.data.redis.core.RedisCallback<Object>) connection -> {
                    for (OrderDTO orderDTO : orderDTOList) {
                        String dedupKey = "seckill:stock:freeze:dedup:" + orderDTO.getOrderNo();
                        connection.setEx(dedupKey.getBytes(), 3600, "1".getBytes());
                    }
                    return null;
                });
            } catch (Exception e) {
                hasError = true;
                log.error("批量冻结库存异常", e);
                throw new BusinessException("批量冻结库存失败");
            }
        } finally {
            // 记录性能指标
            long responseTime = System.currentTimeMillis() - startTime;
            log.info("Stock deduction took {} ms", responseTime);
            
            // 记录连接池状态
            logConnectionPoolStatus("freezeStockBatch-end");
        }
    }

    @Override
    public Integer getStockBySkuId(String skuId) {
        Long skuIdLong = Long.valueOf(skuId);
        return stockCountCache.get(skuIdLong, key -> {
            Integer count = stockMapper.getStockCountBySkuId(key);
            return count != null ? count : 0;
        });
    }
    
    @Override
    public SeckillCompensation createCompensation(OrderDTO orderDTO) {
        try {
            // 检查是否已经存在补偿记录
            SeckillCompensation existing = compensationMapper.selectByOrderNo(Long.valueOf(orderDTO.getOrderNo()));
            if (existing != null) {
                log.warn("补偿记录已存在，订单号: {}", orderDTO.getOrderNo());
                return existing;
            }
            
            // 创建新的补偿记录
            SeckillCompensation compensation = new SeckillCompensation();
            compensation.setId(stockSnowflakeIdUtil.nextId()); // 设置 ID
            compensation.setOrderNo(Long.valueOf(orderDTO.getOrderNo()));
            compensation.setSkuId(Long.valueOf(orderDTO.getSkuId()));
            compensation.setUserId(Long.valueOf(orderDTO.getUserId()));
            // 将 quantity 放入 compensationData (JSON)
            compensation.setCompensationData("{\"quantity\":" + orderDTO.getQuantity() + "}");
            compensation.setStatus(0); // 待处理
            compensation.setCompensationType(0); // 默认补偿任务
            compensation.setRetryCount(0);
            compensation.setMaxRetryCount(3);
            compensation.setCreateTime(LocalDateTime.now());
            compensation.setUpdateTime(LocalDateTime.now());
            
            compensationMapper.insert(compensation);
            
            log.info("创建补偿记录成功，订单号: {}", orderDTO.getOrderNo());
            return compensation;
        } catch (Exception e) {
            log.error("创建补偿记录异常，订单号: {}", orderDTO.getOrderNo(), e);
            throw new BusinessException("创建补偿记录失败");
        }
    }

    // Sentinel 熔断降级方法
    public boolean deductStockBlockHandler(StockDTO stockDTO, BlockException ex) {
        log.warn("库存扣减被 Sentinel 限流，订单号: {}, SKU: {}, 数量: {}", stockDTO.getOrderNo(), stockDTO.getSkuId(), stockDTO.getStockCount());
        return false;
    }

    public boolean deductStockFallback(StockDTO stockDTO, Throwable ex) {
        log.error("库存扣减降级（发生异常），订单号: {}, SKU: {}, 错误: {}", stockDTO.getOrderNo(), stockDTO.getSkuId(), ex.getMessage());
        return false;
    }
    
    /**
     * 记录连接池状态用于监控
     */
    private void logConnectionPoolStatus(String operation) {
        try {
            // HikariCP连接池监控
            ObjectName hikariPoolName = new ObjectName("com.zaxxer.hikari:type=Pool*");
            var hikariPools = mBeanServer.queryNames(hikariPoolName, null);
            if (!hikariPools.isEmpty()) {
                ObjectName poolName = hikariPools.iterator().next();
                Integer activeConnections = (Integer) mBeanServer.getAttribute(poolName, "ActiveConnections");
                Integer totalConnections = (Integer) mBeanServer.getAttribute(poolName, "TotalConnections");
                Integer idleConnections = (Integer) mBeanServer.getAttribute(poolName, "IdleConnections");
                
                if (log.isDebugEnabled()) {
                    log.debug("DB连接池状态 [{}] - Active: {}, Total: {}, Idle: {}", 
                             operation, activeConnections, totalConnections, idleConnections);
                }
                
                // 连接池使用率过高时记录警告
                if (totalConnections > 0 && activeConnections != null) {
                    double usage = (double) activeConnections / totalConnections;
                    if (usage > 0.8) {
                        log.warn("数据库连接池使用率过高: {}%, Active: {}, Total: {}", 
                                Math.round(usage * 100), activeConnections, totalConnections);
                    }
                }
            }
            
            // Redis连接池监控
            ObjectName redisPoolName = new ObjectName("org.apache.commons.pool2:type=GenericObjectPool,name=pool");
            if (mBeanServer.isRegistered(redisPoolName)) {
                Integer redisActive = (Integer) mBeanServer.getAttribute(redisPoolName, "NumActive");
                Integer redisIdle = (Integer) mBeanServer.getAttribute(redisPoolName, "NumIdle");
                
                if (log.isDebugEnabled()) {
                    log.debug("Redis连接池状态 [{}] - Active: {}, Idle: {}", 
                             operation, redisActive, redisIdle);
                }
            }
            
        } catch (Exception e) {
            log.debug("获取连接池状态失败: {}", e.getMessage());
        }
    }
}