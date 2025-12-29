package com.wsj.seckill.stock.service;

import com.wsj.seckill.common.dto.OrderDTO;

/**
 * 秒杀服务接口
 */
public interface SeckillService {
    
    /**
     * 处理秒杀请求
     * 
     * @param orderDTO 订单信息
     * @return 处理结果：true-成功，false-失败
     */
    boolean processSeckill(OrderDTO orderDTO);
}