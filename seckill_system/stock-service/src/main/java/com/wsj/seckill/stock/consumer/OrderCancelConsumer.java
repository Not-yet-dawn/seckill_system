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
 * 订单取消消费者：监听 ORDER_CANCELLED_TOPIC，处理取消的订单
 */
@Slf4j
@Service
@RocketMQMessageListener(topic = "ORDER_CANCELLED_TOPIC", consumerGroup = "seckill_order_cancelled_consumer_group")
public class OrderCancelConsumer implements RocketMQListener<String> {

    @Autowired
    private StockService stockService;
    
    @DubboReference(check = false, timeout = 1000, retries = 0, loadbalance = "shortestresponse", connections = 20)
    private OrderService orderService;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Override
    public void onMessage(String message) {
        try {
            log.info("接收到订单取消消息: {}", message);
            
            OrderDTO order = null;
            String orderNo = null;

            // 兼容逻辑：判断是纯订单号还是 JSON
            if (message.startsWith("{")) {
                order = objectMapper.readValue(message, OrderDTO.class);
                orderNo = order.getOrderNo();
                log.info("从 JSON 消息中解析出订单信息，订单号: {}, SKU: {}, 数量: {}", orderNo, order.getSkuId(), order.getQuantity());
            } else {
                orderNo = message;
                // 1. 查询订单信息
                order = orderService.queryOrderStatus(orderNo);
                if (order == null) {
                    log.warn("无法通过订单号查询到订单信息，订单号: {}", orderNo);
                    return;
                }
            }

            // 2. 检查订单状态，避免重复处理
            // 状态：0-待支付, 1-已支付, 2-超时取消, 3-已取消
            if (order.getStatus() != null && order.getStatus() == 1) {
                log.warn("订单已支付，无法回滚库存，订单号: {}", orderNo);
                return;
            }
            
            // 3. 校验关键参数
            if (order.getSkuId() == null || order.getQuantity() == null) {
                log.error("订单信息不完整，无法回滚库存，订单号: {}", orderNo);
                return;
            }
            
            // 3. 回滚冻结库存
            boolean rollbackSuccess = stockService.rollbackFrozenStock(
                order.getSkuId(), 
                order.getQuantity(),
                orderNo
            );
            
            if (rollbackSuccess) {
                // 4. 更新订单状态为已取消 (如果订单还存在)
                try {
                    orderService.updateOrderStatus(orderNo, 3); // 已取消 (OrderStatusEnum.CANCELED)
                } catch (Exception e) {
                    log.info("更新订单状态失败（可能已被删除），订单号: {}", orderNo);
                }
                
                log.info("订单取消库存回滚成功，订单号: {}", orderNo);
            } else {
                log.warn("回滚冻结库存失败，订单号: {}", orderNo);
            }
        } catch (Exception e) {
            log.error("处理订单取消消息时发生异常，消息内容: {}", message, e);
        }
    }

    @PostConstruct
    public void init() {
        log.info("订单取消消费者初始化完成");
    }

    @PreDestroy
    public void destroy() {
        log.info("订单取消消费者销毁完成");
    }
}