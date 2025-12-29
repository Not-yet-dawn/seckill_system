package com.wsj.seckill.order.service;

import com.wsj.seckill.common.dto.OrderDTO;

import com.baomidou.mybatisplus.extension.service.IService;
import com.wsj.seckill.order.entity.SeckillOrder;
import com.wsj.seckill.order.entity.StockOperationLog;
import com.wsj.seckill.order.entity.SeckillCompensation;
import java.util.List;

/**
 * 订单服务接口：createOrder (处理下单, 返回 order_no), queryOrderStatus (查询订单状态)
 */
public interface OrderService extends com.wsj.seckill.common.dubbo.OrderService, IService<SeckillOrder> {
    
    /**
     * 创建订单
     * @param orderDTO 订单信息
     * @return 订单号
     */
    String createOrder(OrderDTO orderDTO);
    
    /**
     * 查询订单状态
     * @param orderNo 订单号
     * @return 订单信息
     */
    OrderDTO queryOrderStatus(String orderNo);

    /**
     * 更新订单状态
     * @param orderId 订单ID
     * @param status 订单状态
     */
    void updateOrderStatus(String orderId, Integer status);

    /**
     * 根据用户ID获取订单列表
     * @param userId 用户ID
     * @return 订单列表
     */
    List<OrderDTO> getOrdersByUserId(String userId);

    /**
     * 批量保存订单及相关日志
     * @param orders 订单列表
     * @param operationLogs 日志列表
     * @param compensations 补偿列表
     */
    void saveOrderBatch(List<SeckillOrder> orders, 
                       List<StockOperationLog> operationLogs, 
                       List<SeckillCompensation> compensations);

    /**
     * 取消订单
     * @param orderNo 订单号
     */
    void cancelOrder(String orderNo);
}