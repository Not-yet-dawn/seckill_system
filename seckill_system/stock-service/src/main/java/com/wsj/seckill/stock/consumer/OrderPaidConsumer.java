package com.wsj.seckill.stock.consumer;

import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.common.dubbo.OrderService;
import com.wsj.seckill.stock.service.StockService;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * 订单支付成功消费者：监听 ORDER_PAID_TOPIC，处理支付成功的订单
 */
@Slf4j
@Service
@RocketMQMessageListener(
    topic = "ORDER_PAID_TOPIC", 
    consumerGroup = "seckill_order_paid_consumer_group",
    consumeThreadNumber = 128,
    consumeThreadMax = 256
)
public class OrderPaidConsumer implements RocketMQListener<String> {

    @Autowired
    private StockService stockService;
    
    @DubboReference(check = false, timeout = 1000, retries = 0, loadbalance = "shortestresponse", connections = 20)
    private OrderService orderService;

    @Override
    public void onMessage(String orderNo) {
        try {
            if (log.isDebugEnabled()) {
                log.debug("接收到订单支付成功消息，订单号: {}", orderNo);
            }
            
            // 1. 查询订单信息
            OrderDTO order = orderService.queryOrderStatus(orderNo);
            if (order == null) {
                log.warn("订单不存在，订单号: {}", orderNo);
                return;
            }
            
            // 2. 检查订单状态
            // 注意：order-service 已经将状态更新为 1 (已支付) 后才发送的消息
            // 这里我们主要依靠 stockService.deductFrozenStock 的幂等性来防止重复处理
            if (order.getStatus() != 1 && order.getStatus() != 0) {
                log.warn("订单状态非法，订单号: {}, 状态: {}", orderNo, order.getStatus());
                return;
            }
            
            // 3. 扣减冻结库存
            boolean deductSuccess = stockService.deductFrozenStock(
                order.getSkuId(), 
                order.getQuantity(),
                orderNo
            );
            
            if (deductSuccess) {
                if (log.isDebugEnabled()) {
                    log.debug("订单库存扣减成功，订单号: {}", orderNo);
                }
            } else {
                log.warn("扣减冻结库存失败，订单号: {}", orderNo);
            }
        } catch (Exception e) {
            log.error("处理订单支付成功消息时发生异常，订单号: {}", orderNo, e);
        }
    }

    @PostConstruct
    public void init() {
        log.info("订单支付成功消费者初始化完成");
    }

    @PreDestroy
    public void destroy() {
        log.info("订单支付成功消费者销毁完成");
    }
}