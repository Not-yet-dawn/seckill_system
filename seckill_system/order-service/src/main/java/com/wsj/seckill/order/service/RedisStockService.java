package com.wsj.seckill.order.service;

/**
 * Redis 库存操作服务
 * 处理 Redis 层的预扣库存和回滚逻辑
 */
public interface RedisStockService {

    /**
     * 原子预扣库存、限购计数和幂等记录
     * @param userId 用户ID
     * @param skuId 商品ID
     * @param activityId 活动ID
     * @param quantity 扣减数量
     * @param orderNo 订单号 (用于幂等记录)
     * @param orderJson 订单详细信息的 JSON (用于初始化订单状态)
     * @return 1-成功, -1-库存不足, -2-已达限购上限, -3-参数错误, -4-重复下单
     */
    Long preDeductStock(String userId, String skuId, String activityId, Integer quantity, String orderNo, String orderJson);

    /**
     * 原子回滚预扣库存和限购计数
     * @param userId 用户ID
     * @param skuId 商品ID
     * @param activityId 活动ID
     * @param quantity 回滚数量
     * @param mappingKey 映射Key (用于清理幂等记录)
     */
    void rollbackPreDeduction(String userId, String skuId, String activityId, Integer quantity, String mappingKey);
}
