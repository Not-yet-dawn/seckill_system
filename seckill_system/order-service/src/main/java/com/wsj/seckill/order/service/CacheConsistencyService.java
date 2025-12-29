package com.wsj.seckill.order.service;

import com.wsj.seckill.common.util.RedisKeyUtil;
import com.wsj.seckill.order.entity.SeckillOrder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 订单服务缓存一致性处理
 * @deprecated 建议优先使用 {@link RedisStockService}，该类仅用于旧版队列模式
 */
@Deprecated
@Slf4j
@Service
public class CacheConsistencyService {

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    @Qualifier("cacheConsistencyScript")
    private DefaultRedisScript<List<Object>> cacheConsistencyScript;

    /**
     * 获取用户限购Key
     *
     * @param userId     用户ID
     * @param activityId 活动ID
     * @return 限购Key
     */
    private String getLimitKey(Long userId, Long activityId) {
        return RedisKeyUtil.getUserLimitKey(String.valueOf(userId), String.valueOf(activityId));
    }

    /**
     * 预扣库存（使用缓存一致性Lua脚本）
     *
     * @param order     订单信息
     * @param bizRefId  业务引用ID
     * @return 执行结果
     */
    public boolean preDeductStock(SeckillOrder order, String bizRefId) {
        try {
            String stockKey = RedisKeyUtil.getSkuStockKey(String.valueOf(order.getSkuId()));
            String limitKey = getLimitKey(order.getUserId(), order.getActivityId());
            String activityKey = "seckill:activity:" + order.getActivityId();
            String frozenKey = "seckill:frozen:" + order.getSkuId();
            String idempotentKey = "seckill:idempotent:" + bizRefId;

            List<String> keys = Arrays.asList(stockKey, limitKey, activityKey, frozenKey, idempotentKey);
            List<String> args = Arrays.asList(
                String.valueOf(order.getUserId()),
                String.valueOf(order.getSkuId()),
                String.valueOf(order.getActivityId()),
                "1", // 数量通常为1
                bizRefId,
                String.valueOf(System.currentTimeMillis())
            );

            List<Object> result = redisTemplate.execute(cacheConsistencyScript, keys, args.toArray());

            if (result != null && result.size() > 0) {
                Long status = (Long) result.get(0);
                if (status == 1) {
                    log.info("库存预扣成功, orderNo: {}, bizRefId: {}, 剩余库存: {}", 
                            order.getOrderNo(), bizRefId, result.get(2));
                    return true;
                } else {
                    log.warn("库存预扣失败, orderNo: {}, bizRefId: {}, 原因: {}", 
                            order.getOrderNo(), bizRefId, result.get(1));
                }
            }
        } catch (Exception e) {
            log.error("库存预扣异常, orderNo: {}, bizRefId: {}", order.getOrderNo(), bizRefId, e);
        }
        return false;
    }

    /**
     * 检查Redis缓存中的库存
     *
     * @param skuId SKU ID
     * @return 库存数量
     */
    public Integer checkStockFromCache(Long skuId) {
        try {
            String stockKey = RedisKeyUtil.getSkuStockKey(String.valueOf(skuId));
            Object stockObj = redisTemplate.opsForValue().get(stockKey);
            if (stockObj != null) {
                return Integer.parseInt(stockObj.toString());
            }
        } catch (Exception e) {
            log.error("检查缓存库存失败, skuId: {}", skuId, e);
        }
        return null;
    }

    /**
     * 检查用户限购状态
     *
     * @param userId     用户ID
     * @param activityId 活动ID
     * @return 已购买数量
     */
    public Integer checkUserLimitFromCache(Long userId, Long activityId) {
        try {
            String limitKey = RedisKeyUtil.getUserLimitKey(String.valueOf(userId), String.valueOf(activityId));
            Object limitObj = redisTemplate.opsForValue().get(limitKey);
            if (limitObj != null) {
                return Integer.parseInt(limitObj.toString());
            }
        } catch (Exception e) {
            log.error("检查用户限购失败, userId: {}, activityId: {}", userId, activityId, e);
        }
        return 0;
    }

    /**
     * 缓存订单信息（可选）
     *
     * @param order 订单信息
     */
    public void cacheOrder(SeckillOrder order) {
        try {
            String orderKey = "seckill:order:" + order.getOrderNo();
            redisTemplate.opsForHash().put(orderKey, "orderNo", order.getOrderNo().toString());
            redisTemplate.opsForHash().put(orderKey, "userId", order.getUserId().toString());
            redisTemplate.opsForHash().put(orderKey, "skuId", order.getSkuId().toString());
            redisTemplate.opsForHash().put(orderKey, "activityId", order.getActivityId().toString());
            redisTemplate.opsForHash().put(orderKey, "status", order.getStatus().toString());
            redisTemplate.opsForHash().put(orderKey, "price", order.getPrice().toString());
            
            // 订单缓存保留30分钟
            redisTemplate.expire(orderKey, 30, TimeUnit.MINUTES);
            
            log.debug("订单信息已缓存, orderNo: {}", order.getOrderNo());
        } catch (Exception e) {
            log.error("缓存订单信息失败, orderNo: {}", order.getOrderNo(), e);
        }
    }
}