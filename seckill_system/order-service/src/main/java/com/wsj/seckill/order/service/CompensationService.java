package com.wsj.seckill.order.service;

/**
 * 补偿服务接口：triggerCompensation (手动触发补偿, 输入 order_no 或全量)
 */
public interface CompensationService {
    
    /**
     * 触发补偿
     * @param orderNo 订单号（可选，为空则全量 PENDING 补偿）
     * @return 触发的补偿任务数量
     */
    int triggerCompensation(String orderNo);
}