package com.wsj.seckill.common.util;

import cn.hutool.core.util.StrUtil;

/**
 * Redis Key 生成工具：提供标准化的 Key 前缀和生成方法
 * （如 seckill:order:{userId}:{skuId} for 幂等, seckill:msg:{MessageId} for 去重）
 */
public class RedisKeyUtil {
    
    private static final String SECKILL_ORDER_KEY_PREFIX = "seckill:order:{}:{}";
    private static final String SECKILL_MSG_KEY_PREFIX = "seckill:msg:{}";
    private static final String SKU_STOCK_KEY_PREFIX = "seckill:stock:sku:";
    private static final String SKU_BLOOM_FILTER_KEY = "seckill:bloom:sku";
    private static final String SKU_LOCK_KEY_PREFIX = "seckill:lock:sku:";
    private static final String USER_LIMIT_KEY_PREFIX = "seckill:limit:{}:{}";
    private static final String USER_LOCK_KEY_PREFIX = "seckill:lock:{}:{}";
    private static final String USER_ORDER_MAPPING_KEY_PREFIX = "seckill:user:order:{}:{}";
    private static final String ORDER_STATUS_KEY_PREFIX = "seckill:order:status:{}";
    private static final String USER_IDS_KEY = "snowflake:userids";
    private static final String ORDER_IDS_KEY = "snowflake:orderids";
    private static final String SECKILL_ORDER_REQUEST_QUEUE_KEY = "order:req:{}";
    public static final long DEDUP_KEY_TTL_SECONDS = 3600; // 幂等 Key 的过期时间，单位秒
    private static final String SECKILL_REQUEST_QUEUE_BASE_KEY = "seckill:request:queue:base";

    /**
     * 生成用户限购的 Redis key
     * @param userId 用户ID
     * @param activityId 活动ID
     * @return Redis key
     */
    public static String getUserLimitKey(String userId, String activityId) {
        return StrUtil.format(USER_LIMIT_KEY_PREFIX, userId, activityId);
    }

    /**
     * 生成订单状态缓存的 Redis key
     * @param orderNo 订单号
     * @return Redis key
     */
    public static String getOrderStatusKey(String orderNo) {
        return StrUtil.format(ORDER_STATUS_KEY_PREFIX, orderNo);
    }

    /**
     * 生成用户秒杀锁的 Redis key
     * @param userId 用户ID
     * @param activityId 活动ID
     * @return Redis key
     */
    public static String getUserLockKey(String userId, String activityId) {
        return StrUtil.format(USER_LOCK_KEY_PREFIX, userId, activityId);
    }

    /**
     * 生成用户订单映射的 Redis key
     * @param userId 用户ID
     * @param skuId SKU ID
     * @return Redis key
     */
    public static String getUserOrderMappingKey(String userId, String skuId) {
        return StrUtil.format(USER_ORDER_MAPPING_KEY_PREFIX, userId, skuId);
    }

    /**
     * 生成订单幂等性检查的 Redis key
     * @param userId 用户ID
     * @param skuId SKU ID
     * @return Redis key
     */
    public static String buildSeckillOrderKey(String userId, String skuId) {
        return StrUtil.format(SECKILL_ORDER_KEY_PREFIX, userId, skuId);
    }

    /**
     * 生成消息去重的 Redis key
     * @param messageId 消息ID
     * @return Redis key
     */
    public static String buildSeckillMsgKey(String messageId) {
        return StrUtil.format(SECKILL_MSG_KEY_PREFIX, messageId);
    }

    /**
     * 生成 SKU 库存的 Redis key
     * @param skuId SKU ID
     * @return Redis key
     */
    public static String getSkuStockKey(String skuId) {
        return SKU_STOCK_KEY_PREFIX + skuId;
    }

    /**
     * 生成 SKU 冻结库存的 Redis key
     * @param skuId SKU ID
     * @return Redis key
     */
    public static String getSkuFrozenStockKey(String skuId) {
        return "seckill:stock:frozen:" + skuId;
    }

    /**
     * 获取 SKU 布隆过滤器的 Redis key
     * @return Redis key
     */
    public static String getSkuBloomFilterKey() {
        return SKU_BLOOM_FILTER_KEY;
    }

    /**
     * 生成 SKU 锁的 Redis key
     * @param skuId SKU ID
     * @return Redis key
     */
    public static String getSkuLockKey(String skuId) {
        return SKU_LOCK_KEY_PREFIX + skuId;
    }

    /**
     * 获取用户ID列表的 Redis key
     * @return Redis key
     */
    public static String getUserIdsKey() {
        return USER_IDS_KEY;
    }

    /**
     * 获取订单ID列表的 Redis key
     * @return Redis key
     */
    public static String getOrderIdsKey() {
        return ORDER_IDS_KEY;
    }

    /**
     * 生成秒杀去重 Key
     * @param orderNo 订单号
     * @param skuId SKU ID
     * @return Redis Key
     */
    public static String getDedupKey(String orderNo, String skuId) {
        return "seckill:dedup:" + orderNo + ":" + skuId;
    }

    /**
     * 生成秒杀请求队列的 Redis key
     * @param skuId SKU ID
     * @return Redis key
     */
    public static String getOrderRequestQueueKey(String skuId) {
        return StrUtil.format(SECKILL_ORDER_REQUEST_QUEUE_KEY, skuId);
    }

    /**
     * 获取秒杀请求队列的基础 Redis key
     * @return Redis key
     */
    public static String getSeckillRequestQueueBaseKey() {
        return SECKILL_REQUEST_QUEUE_BASE_KEY;
    }
}