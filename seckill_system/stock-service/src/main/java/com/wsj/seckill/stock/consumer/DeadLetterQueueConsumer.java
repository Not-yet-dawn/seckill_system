package com.wsj.seckill.stock.consumer;

import com.wsj.seckill.common.dto.OrderDTO;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * 死信队列消费者：处理死信消息，进行人工干预或自动补偿
 */
@Slf4j
@Service
// @RocketMQMessageListener(topic = "ORDER_CREATE_TOPIC", consumerGroup = "seckill_order_dlq_consumer_group") // 暂时禁用冗余消费者
public class DeadLetterQueueConsumer implements RocketMQListener<OrderDTO> {

    @Override
    public void onMessage(OrderDTO orderDTO) {
        try {
            log.info("接收到死信消息，订单号: {}, 用户ID: {}, SKU: {}, 数量: {}",
                orderDTO.getOrderNo(), orderDTO.getUserId(), orderDTO.getSkuId(), orderDTO.getQuantity());

            // TODO: 实现死信处理逻辑，如人工干预、自动补偿等
            // 这里只是记录日志，实际应用中可能需要更复杂的处理逻辑
            log.warn("死信消息处理完成，订单号: {}", orderDTO.getOrderNo());
        } catch (Exception e) {
            log.error("处理死信消息时发生异常，订单号: {}", orderDTO.getOrderNo(), e);
        }
    }

    @PostConstruct
    public void init() {
        log.info("死信队列消费者初始化完成");
    }

    @PreDestroy
    public void destroy() {
        log.info("死信队列消费者销毁完成");
    }
}