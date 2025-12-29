package com.wsj.seckill.order.service.impl;

import com.wsj.seckill.order.service.CompensationService;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.stereotype.Service;

/**
 * 补偿服务实现：手动触发 ReconciliationJob 的补偿逻辑
 * (selectPendingOrdersByTime, convertAndSend 重发消息)
 */
@DubboService
@Service
public class CompensationServiceImpl implements CompensationService {
    
    @Override
    public int triggerCompensation(String orderNo) {
        // 实际实现中会触发补偿逻辑
        // 1. 查询待补偿的订单
        // 2. 重新发送 RocketMQ 消息
        
        // 这里返回模拟的补偿任务数量
        return orderNo == null ? 10 : 1;
    }
}