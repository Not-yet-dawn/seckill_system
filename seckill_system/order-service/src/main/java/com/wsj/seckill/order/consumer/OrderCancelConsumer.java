package com.wsj.seckill.order.consumer;

import com.wsj.seckill.order.entity.SeckillOrder;
import com.wsj.seckill.order.mapper.SeckillOrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 订单取消消费者（订单服务）：负责清理 Redis 相关的限购和防重缓存
 */
@Slf4j
@Component
@RocketMQMessageListener(topic = "ORDER_CANCELLED_TOPIC", consumerGroup = "order-service-cancel-group")
public class OrderCancelConsumer implements RocketMQListener<String> {

    @Autowired
    private SeckillOrderMapper seckillOrderMapper;

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    private com.wsj.seckill.order.service.RedisStockService redisStockService;

    @Autowired
    private com.fasterxml.jackson.databind.ObjectMapper objectMapper;

    @Override
    public void onMessage(String message) {
        try {
            log.info("接收到订单取消消息: {}", message);
            
            String orderNo;
            String userId;
            String skuId;
            String activityId;
            Integer quantity;

            // 兼容逻辑：判断是纯订单号还是 JSON
            if (message.startsWith("{")) {
                com.wsj.seckill.common.dto.OrderDTO orderDTO = objectMapper.readValue(message, com.wsj.seckill.common.dto.OrderDTO.class);
                orderNo = orderDTO.getOrderNo();
                userId = orderDTO.getUserId();
                skuId = orderDTO.getSkuId();
                activityId = orderDTO.getActivityId();
                quantity = orderDTO.getQuantity();
            } else {
                orderNo = message;
                // 1. 查询订单信息
                SeckillOrder order = seckillOrderMapper.selectByOrderNo(Long.valueOf(orderNo));
                if (order == null) {
                    log.warn("订单不存在，无法清理缓存，订单号: {}", orderNo);
                    return;
                }
                userId = String.valueOf(order.getUserId());
                skuId = String.valueOf(order.getSkuId());
                activityId = String.valueOf(order.getActivityId());
                quantity = order.getQuantity();
            }

            // 2. 回滚 Redis 预扣库存和限购 (使用原子 Lua 脚本)
            String mappingKey = com.wsj.seckill.common.util.RedisKeyUtil.getUserOrderMappingKey(userId, skuId);
            redisStockService.rollbackPreDeduction(userId, skuId, activityId, quantity, mappingKey);
            log.info("已回滚 Redis 预扣库存和限购，用户ID: {}, SKU: {}, 数量: {}", userId, skuId, quantity);

            // 3. 移除用户下单映射缓存（防重）- 已经在 rollbackPreDeduction 的 Lua 脚本中完成，这里作为冗余清理
            Boolean removed = redisTemplate.delete(mappingKey);
            log.info("移除防重缓存，key: {}, 结果: {}", mappingKey, removed);

            // 4. 从数据库中物理删除该订单记录，以释放 uk_user_activity 唯一索引，允许用户重新下单
            try {
                // 根据用户要求，已取消订单不显示，且为了允许重新下单，我们选择物理删除
                // order_no 是主键，直接使用 deleteById
                seckillOrderMapper.deleteById(Long.valueOf(orderNo));
                log.info("已从数据库中删除取消的订单记录，释放唯一索引，订单号: {}", orderNo);
            } catch (Exception e) {
                log.error("删除订单记录失败，订单号: {}", orderNo, e);
            }

            log.info("订单取消缓存及记录清理完成，订单号: {}", orderNo);
        } catch (Exception e) {
            log.error("处理订单取消消息清理缓存时发生异常，消息内容: {}", message, e);
        }
    }
}
