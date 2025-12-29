package com.wsj.seckill.common.dubbo;

import com.wsj.seckill.common.dto.OrderDTO;

/**
 * 订单服务Dubbo接口
 */
public interface OrderService {
    
    /**
     * 查询订单状态
     * @param orderNo 订单号
     * @return 订单信息
     */
    OrderDTO queryOrderStatus(String orderNo);
    
    /**
     * 更新订单状态
     * @param orderNo 订单号
     * @param status 订单状态
     */
    void updateOrderStatus(String orderNo, Integer status);
}