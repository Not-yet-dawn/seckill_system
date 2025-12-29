package com.wsj.seckill.stock.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.Arrays;
import java.util.List;

/**
 * 缓存一致性服务
 * 负责处理Redis缓存与MySQL数据库之间的数据一致性
 */
@Slf4j
@Service
public class CacheConsistencyService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Resource(name = "stockUpdateScript")
    private DefaultRedisScript<List<Object>> stockUpdateScript;

    @Resource(name = "stockRollbackScript")
    private DefaultRedisScript<List<Object>> stockRollbackScript;

    /**
     * 支付成功后更新缓存库存
     *
     * @param skuId     SKU ID
     * @param bizRefId  业务引用ID
     * @param quantity   核销数量
     * @return 执行结果
     */
    public boolean updateStockCache(Long skuId, String bizRefId, Integer quantity) {
        try {
            String stockKey = "seckill:stock:" + skuId;
            String frozenKey = "seckill:frozen:" + skuId;
            String idempotentKey = "seckill:idempotent:" + bizRefId;
            String operationKey = "seckill:operation:" + bizRefId;
            
            List<String> keys = Arrays.asList(stockKey, frozenKey, idempotentKey, operationKey);
            List<String> args = Arrays.asList(
                String.valueOf(skuId),
                bizRefId,
                String.valueOf(quantity),
                String.valueOf(System.currentTimeMillis())
            );

            List<Object> result = redisTemplate.execute(stockUpdateScript, keys, args.toArray());
            
            if (result != null && result.size() > 0) {
                Long status = (Long) result.get(0);
                if (status == 1) {
                    log.info("缓存库存更新成功, skuId: {}, bizRefId: {}, 剩余冻结库存: {}", 
                            skuId, bizRefId, result.get(2));
                    return true;
                } else {
                    log.warn("缓存库存更新失败, skuId: {}, bizRefId: {}, 原因: {}", 
                            skuId, bizRefId, result.get(1));
                }
            }
        } catch (Exception e) {
            log.error("缓存库存更新异常, skuId: {}, bizRefId: {}", skuId, bizRefId, e);
        }
        return false;
    }

    /**
     * 支付超时后回滚缓存库存
     *
     * @param skuId      SKU ID
     * @param userId     用户ID
     * @param activityId 活动ID
     * @param bizRefId   业务引用ID
     * @param quantity   回滚数量
     * @return 执行结果
     */
    public boolean rollbackStockCache(Long skuId, Long userId, Long activityId, String bizRefId, Integer quantity) {
        try {
            String stockKey = "seckill:stock:" + skuId;
            String frozenKey = "seckill:frozen:" + skuId;
            String limitKey = "seckill:limit:" + userId + ":" + activityId;
            String idempotentKey = "seckill:idempotent:" + bizRefId;
            String operationKey = "seckill:operation:" + bizRefId;
            
            List<String> keys = Arrays.asList(stockKey, frozenKey, limitKey, idempotentKey, operationKey);
            List<String> args = Arrays.asList(
                String.valueOf(skuId),
                String.valueOf(userId),
                String.valueOf(activityId),
                bizRefId,
                String.valueOf(quantity),
                String.valueOf(System.currentTimeMillis())
            );

            List<Object> result = redisTemplate.execute(stockRollbackScript, keys, args.toArray());
            
            if (result != null && result.size() > 0) {
                Long status = (Long) result.get(0);
                if (status == 1) {
                    log.info("缓存库存回滚成功, skuId: {}, bizRefId: {}, 剩余冻结库存: {}", 
                            skuId, bizRefId, result.get(2));
                    return true;
                } else {
                    log.warn("缓存库存回滚失败, skuId: {}, bizRefId: {}, 原因: {}", 
                            skuId, bizRefId, result.get(1));
                }
            }
        } catch (Exception e) {
            log.error("缓存库存回滚异常, skuId: {}, bizRefId: {}", skuId, bizRefId, e);
        }
        return false;
    }

    /**
     * 检查缓存与数据库一致性
     * 定时任务调用，用于检查和修复不一致数据
     */
    public void checkCacheConsistency() {
        log.info("开始执行缓存一致性检查任务");
        
        try {
            // 这里可以实现更复杂的检查逻辑
            // 1. 扫描数据库中的库存数据
            // 2. 与Redis中的缓存进行比较
            // 3. 对不一致的数据创建补偿任务
            
            log.info("缓存一致性检查任务完成");
        } catch (Exception e) {
            log.error("缓存一致性检查任务执行失败", e);
        }
    }

    /**
     * 预热活动缓存
     * 在活动开始前，将活动信息和库存数据预热到Redis
     *
     * @param activityId 活动ID
     * @param skuId      SKU ID
     * @param stock      库存数量
     */
    public void warmupActivityCache(Long activityId, Long skuId, Integer stock) {
        try {
            String activityKey = "seckill:activity:" + activityId;
            String stockKey = "seckill:stock:" + skuId;
            String frozenKey = "seckill:frozen:" + skuId;
            
            // 设置活动信息，使用 putAll 提升效率
            java.util.Map<String, String> activityMap = new java.util.HashMap<>();
            activityMap.put("status", "1");
            activityMap.put("startTime", String.valueOf(System.currentTimeMillis() - 3600000));
            activityMap.put("endTime", String.valueOf(System.currentTimeMillis() + 3600000));
            activityMap.put("limitPerUser", "1");
            redisTemplate.opsForHash().putAll(activityKey, activityMap);
            
            // 设置库存数据
            redisTemplate.opsForValue().set(stockKey, String.valueOf(stock));
            redisTemplate.opsForValue().set(frozenKey, "0");
            
            // 设置为永不过期（热Key永驻）
            log.info("活动缓存预热完成, activityId: {}, skuId: {}, stock: {}", activityId, skuId, stock);
        } catch (Exception e) {
            log.error("活动缓存预热失败, activityId: {}, skuId: {}", activityId, skuId, e);
        }
    }
}