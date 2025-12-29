package com.wsj.seckill.stock.service;

import com.wsj.seckill.stock.entity.SeckillCompensation;

/**
 * 补偿服务接口：定义 processCompensation (处理补偿), retryFailedCompensations (重试失败的补偿)
 */
public interface CompensationService {
    
    /**
     * 处理补偿任务
     * @param orderId 订单ID
     * @param skuId SKU ID
     * @param quantity 数量
     * @return 是否成功
     */
    boolean processCompensation(String orderId, String skuId, int quantity);
    
    /**
     * 重试失败的补偿任务
     * @param maxRetryCount 最大重试次数
     * @return 处理成功的任务数量
     */
    int retryFailedCompensations(int maxRetryCount);
    
    /**
     * 创建补偿记录
     * @param orderNo 订单号
     * @param skuId SKU ID
     * @param userId 用户ID
     * @param quantity 数量
     * @return 补偿记录
     */
    SeckillCompensation createCompensation(String orderNo, String skuId, String userId, int quantity);
    
    /**
     * 处理支付成功的补偿任务
     * @param orderId 订单ID
     * @param skuId SKU ID
     * @param quantity 数量
     * @return 是否成功
     */
    boolean processPaidCompensation(String orderId, String skuId, int quantity);
    
    /**
     * 处理订单取消的补偿任务
     * @param orderId 订单ID
     * @param skuId SKU ID
     * @param quantity 数量
     * @return 是否成功
     */
    boolean processCancelCompensation(String orderId, String skuId, int quantity);
}