package com.wsj.seckill.order.consumer;

import com.wsj.seckill.order.service.OrderService;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

@Component
@RocketMQMessageListener(
    topic = "payment-success-topic", 
    consumerGroup = "order-service-consumer-group",
    consumeThreadNumber = 128,
    consumeThreadMax = 256
)
public class PaymentSuccessConsumer implements RocketMQListener<String> {

    @Autowired
    private OrderService orderService;

    @Override
    public void onMessage(String orderId) {
        orderService.updateOrderStatus(orderId, 1); // 1 表示已支付
    }
}