package com.wsj.seckill.order.job;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.order.entity.SeckillCompensation;
import com.wsj.seckill.order.entity.SeckillOrder;
import com.wsj.seckill.order.mapper.SeckillCompensationMapper;
import com.wsj.seckill.order.mapper.SeckillOrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.List;

/**
 * 补偿定时任务：定期扫描并处理补偿记录
 */
@Component
@Slf4j
public class CompensationJob {

    @Autowired
    private SeckillCompensationMapper seckillCompensationMapper;
    
    @Autowired
    private SeckillOrderMapper seckillOrderMapper;

    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    @Autowired
    private org.springframework.data.redis.core.StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 每5分钟执行一次，处理待补偿的记录
     */
    @Scheduled(fixedDelay = 300000)
    public void processCompensationRecords() {
        try {
            if (log.isDebugEnabled()) {
                log.debug("开始处理补偿记录");
            }
            
            // 查询待处理的补偿记录（状态为0）
            List<SeckillCompensation> pendingCompensations = seckillCompensationMapper.selectListByStatus(0);
            if (pendingCompensations.isEmpty()) {
                return;
            }
            
            int processedCount = 0;
            for (SeckillCompensation compensation : pendingCompensations) {
                // 1. 检查订单是否已经成功入库
                SeckillOrder existingOrder = seckillOrderMapper.selectByOrderNo(compensation.getOrderNo());
                if (existingOrder != null) {
                    // 订单已存在，说明入库补偿已完成（可能只是还没支付）
                    // 检查是否已经超过支付时限，如果没超过，不需要重新发送下单消息
                    if (existingOrder.getStatus() != 0) {
                        // 订单状态已改变，标记补偿记录为已完成
                        compensation.setStatus(1);
                        compensation.setUpdateTime(LocalDateTime.now());
                        seckillCompensationMapper.updateById(compensation);
                    }
                    continue; 
                }

                // 2. 检查重试次数是否超过限制
                if (compensation.getRetryCount() >= 5) {
                    // 标记为失败
                    compensation.setStatus(2);
                    compensation.setLastError("超过最大重试次数");
                    seckillCompensationMapper.updateById(compensation);
                    log.warn("补偿记录超过最大重试次数，标记为失败，补偿ID: {}", compensation.getId());
                    continue;
                }
                
                // 检查是否到达下次重试时间
                if (compensation.getNextRetryTime() != null && 
                    compensation.getNextRetryTime().isAfter(LocalDateTime.now())) {
                    continue;
                }
                
                // 重新发送消息
                try {
                    // 构造OrderDTO
                    OrderDTO orderDTO = new OrderDTO();
                    orderDTO.setOrderNo(String.valueOf(compensation.getOrderNo()));
                    orderDTO.setUserId(String.valueOf(compensation.getUserId()));
                    orderDTO.setSkuId(String.valueOf(compensation.getSkuId()));
                    
                    // 解析 compensationData 获取 quantity
                    if (compensation.getCompensationData() != null) {
                        JsonNode node = objectMapper.readTree(compensation.getCompensationData());
                        if (node.has("quantity")) {
                            orderDTO.setQuantity(node.get("quantity").asInt());
                        }
                    }
                    
                    // 发送 RocketMQ 消息
                    Message<OrderDTO> message = MessageBuilder.withPayload(orderDTO).build();
                    SendResult sendResult = rocketMQTemplate.syncSend("ORDER_CREATE_TOPIC", message);
                    
                    if (sendResult.getSendStatus() == SendStatus.SEND_OK) {
                        // 发送成功，标记为已处理
                        compensation.setStatus(1);
                        compensation.setUpdateTime(LocalDateTime.now());
                        seckillCompensationMapper.updateById(compensation);
                        processedCount++;
                        log.info("重新发送消息成功，补偿ID: {}", compensation.getId());
                    } else {
                        // 发送失败，更新重试次数和下次重试时间
                        updateRetryInfo(compensation, "消息发送失败: " + sendResult.getSendStatus());
                        log.warn("重新发送消息失败，补偿ID: {}, 发送状态: {}", compensation.getId(), sendResult.getSendStatus());
                    }
                } catch (Exception e) {
                    // 发送异常，更新重试次数和下次重试时间
                    updateRetryInfo(compensation, "消息发送异常: " + e.getMessage());
                    log.error("重新发送消息异常，补偿ID: {}", compensation.getId(), e);
                }
            }
            if (processedCount > 0 && log.isDebugEnabled()) {
                log.debug("补偿记录处理完成，总计: {}, 成功: {}", pendingCompensations.size(), processedCount);
            }
        } catch (Exception e) {
            log.error("处理补偿记录任务异常", e);
        }
    }

    /**
     * 每5分钟执行一次，清理超时的订单
     */
    @Scheduled(fixedDelay = 300000)
    public void cleanupTimeoutOrders() {
        try {
            if (log.isDebugEnabled()) {
                log.debug("开始清理超时订单");
            }
            // 1分钟超时 (测试用，原为30分钟)
            LocalDateTime timeoutTime = LocalDateTime.now().minusMinutes(1);
            Date timeoutDate = java.sql.Timestamp.valueOf(timeoutTime);
            
            List<SeckillOrder> timeoutOrders = seckillOrderMapper.selectPendingOrdersByTime(timeoutDate);
            
            for (SeckillOrder order : timeoutOrders) {
                log.info("清理超时订单，订单号: {}", order.getOrderNo());
                
                // 1. 构造订单取消消息 (包含完整信息，避免消费者查询数据库)
                try {
                    OrderDTO cancelDTO = new OrderDTO();
                    cancelDTO.setOrderNo(String.valueOf(order.getOrderNo()));
                    cancelDTO.setUserId(String.valueOf(order.getUserId()));
                    cancelDTO.setSkuId(String.valueOf(order.getSkuId()));
                    cancelDTO.setActivityId(String.valueOf(order.getActivityId()));
                    cancelDTO.setQuantity(order.getQuantity());
                    cancelDTO.setStatus(3); // 已取消
                    
                    String messageJson = objectMapper.writeValueAsString(cancelDTO);
                    rocketMQTemplate.convertAndSend("ORDER_CANCELLED_TOPIC", messageJson);
                    log.info("已发送订单取消详细消息，订单号: {}", order.getOrderNo());
                    
                    // 2. 清理 Redis 中的用户订单映射，允许用户重新下单
                    String userOrderKey = com.wsj.seckill.common.util.RedisKeyUtil.getUserOrderMappingKey(
                            String.valueOf(order.getUserId()), String.valueOf(order.getSkuId()));
                    redisTemplate.delete(userOrderKey);
                    log.info("已清理 Redis 订单映射，Key: {}", userOrderKey);

                    // 3. 删除订单记录以释放唯一索引，允许用户重新下单
                    seckillOrderMapper.deleteById(order.getOrderNo());
                    log.info("已删除超时订单记录，释放唯一索引，订单号: {}", order.getOrderNo());
                } catch (Exception e) {
                    log.error("清理超时订单失败，订单号: {}", order.getOrderNo(), e);
                }
            }
            log.info("超时订单清理完成，共清理: {} 条", timeoutOrders.size());
        } catch (Exception e) {
            log.error("清理超时订单任务异常", e);
        }
    }

    private void updateRetryInfo(SeckillCompensation compensation, String error) {
        int newRetryCount = compensation.getRetryCount() + 1;
        compensation.setRetryCount(newRetryCount);
        compensation.setNextRetryTime(calculateNextRetryTime(newRetryCount));
        compensation.setLastError(error);
        compensation.setUpdateTime(LocalDateTime.now());
        seckillCompensationMapper.updateById(compensation);
    }

    private LocalDateTime calculateNextRetryTime(int retryCount) {
        // 指数退避策略：1m, 5m, 15m
        long minutes = (long) Math.pow(5, retryCount - 1);
        if (minutes > 60) minutes = 60; // 最多1小时
        return LocalDateTime.now().plusMinutes(minutes);    }
}