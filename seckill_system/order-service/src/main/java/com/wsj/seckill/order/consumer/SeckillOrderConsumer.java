package com.wsj.seckill.order.consumer;

import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.order.entity.SeckillCompensation;
import com.wsj.seckill.order.entity.SeckillOrder;
import com.wsj.seckill.order.mapper.SeckillOrderMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigInteger;
import java.time.LocalDateTime;

import com.wsj.seckill.order.service.OrderService;
import com.wsj.seckill.common.util.SnowflakeIdUtil;
import org.springframework.beans.factory.annotation.Qualifier;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.redis.core.StringRedisTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wsj.seckill.common.util.RedisKeyUtil;
import java.util.concurrent.*;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;

/**
 * 秒杀订单消费者：负责将异步下单消息持久化到数据库
 * 引入本地队列实现真正的批量入库
 */
@Slf4j
@Component
@RocketMQMessageListener(
    topic = "ORDER_CREATE_TOPIC", 
    consumerGroup = "seckill_order_group_db",
    consumeThreadNumber = 500,
    consumeThreadMax = 1000
)
public class SeckillOrderConsumer implements RocketMQListener<OrderDTO> {

    @Autowired
    private OrderService orderService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    @Qualifier("orderSnowflakeIdUtil")
    private SnowflakeIdUtil snowflakeIdUtil;

    // 本地缓冲队列 - 增大容量
    private final BlockingQueue<OrderDTO> orderQueue = new LinkedBlockingQueue<>(50000);
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(16);
    private static final int BATCH_SIZE = 6000;
    private static final long FLUSH_INTERVAL_MS = 1;
    
    // 自适应批处理参数
    private volatile int currentBatchSize = BATCH_SIZE;
    private volatile long lastProcessTime = System.currentTimeMillis();
    private static final int MIN_BATCH_SIZE = 1000;
    private static final int MAX_BATCH_SIZE = 10000;

    @PostConstruct
    public void init() {
        scheduler.scheduleWithFixedDelay(this::flushOrders, FLUSH_INTERVAL_MS, FLUSH_INTERVAL_MS, TimeUnit.MILLISECONDS);
        log.info("秒杀订单批量入库消费者初始化完成，BatchSize: {}, Interval: {}ms, 自适应批处理已启用", BATCH_SIZE, FLUSH_INTERVAL_MS);
    }

    @PreDestroy
    public void shutdown() {
        scheduler.shutdown();
        flushOrders(); // 退出前最后刷新一次
    }

    @Override
    public void onMessage(OrderDTO orderDTO) {
        if (orderDTO == null) {
            return;
        }

        // 1. 幂等性检查 (提前到入队前，减少队列压力)
        StringBuilder sb = new StringBuilder(64);
        sb.append("seckill:order:consume:dedup:").append(orderDTO.getOrderNo());
        String dedupKey = sb.toString();
        Boolean isAbsent = redisTemplate.opsForValue().setIfAbsent(dedupKey, "1", 30, TimeUnit.MINUTES);
        if (isAbsent == null || !isAbsent) {
            return;
        }

        // 2. 放入本地缓冲队列
        if (!orderQueue.offer(orderDTO)) {
            log.warn("本地订单缓冲队列已满，直接同步处理订单: {}", orderDTO.getOrderNo());
            processSingleOrder(orderDTO);
        }
    }

    private void flushOrders() {
        try {
            // 自适应批处理大小调整
            adjustBatchSize();
            
            List<OrderDTO> batch = new ArrayList<>(currentBatchSize);
            orderQueue.drainTo(batch, currentBatchSize);
            if (batch.isEmpty()) {
                return;
            }

            long startTime = System.currentTimeMillis();
            processBatch(batch);
            lastProcessTime = System.currentTimeMillis() - startTime;
        } catch (Exception e) {
            log.error("批量刷新订单异常", e);
        }
    }
    
    /**
     * 基于系统负载自适应调整批处理大小
     */
    private void adjustBatchSize() {
        int queueSize = orderQueue.size();
        
        // 根据队列大小和处理时间动态调整批处理大小
        if (queueSize > 15000 && lastProcessTime < 100) {
            // 队列积压严重但处理快，增加批处理大小
            currentBatchSize = Math.min(currentBatchSize + 300, MAX_BATCH_SIZE);
        } else if (queueSize < 2000 || lastProcessTime > 300) {
            // 队列压力小或处理慢，减少批处理大小
            currentBatchSize = Math.max(currentBatchSize - 150, MIN_BATCH_SIZE);
        }
        
        if (log.isDebugEnabled() && currentBatchSize != BATCH_SIZE) {
            log.debug("自适应调整批处理大小: {} -> {}, 队列大小: {}, 上次处理时间: {}ms", 
                     BATCH_SIZE, currentBatchSize, queueSize, lastProcessTime);
        }
    }

    private void processBatch(List<OrderDTO> batch) {
        List<SeckillOrder> orders = new ArrayList<>(batch.size());
        List<SeckillCompensation> compensations = new ArrayList<>(batch.size());
        LocalDateTime now = LocalDateTime.now();

        for (OrderDTO orderDTO : batch) {
            try {
                Long orderNo = Long.valueOf(orderDTO.getOrderNo());
                
                SeckillOrder order = new SeckillOrder();
                order.setOrderNo(orderNo);
                
                // 增加空值和非数字校验，避免 NumberFormatException
                if (orderDTO.getUserId() != null && !orderDTO.getUserId().isEmpty()) {
                    order.setUserId(Long.valueOf(orderDTO.getUserId()));
                }
                
                if (orderDTO.getSkuId() != null && !orderDTO.getSkuId().isEmpty()) {
                    order.setSkuId(Long.valueOf(orderDTO.getSkuId()));
                }
                
                if (orderDTO.getActivityId() != null && !orderDTO.getActivityId().isEmpty()) {
                    order.setActivityId(Long.valueOf(orderDTO.getActivityId()));
                }

                order.setQuantity(orderDTO.getQuantity());
                order.setPrice(orderDTO.getPrice() != null ? new BigInteger(orderDTO.getPrice()) : BigInteger.ZERO);
                order.setTotalAmount(orderDTO.getAmount() != null ? new BigInteger(orderDTO.getAmount()) : BigInteger.ZERO);
                order.setStatus(0);
                order.setCreateTime(now);
                order.setUpdateTime(now);
                orders.add(order);

                SeckillCompensation compensation = new SeckillCompensation();
                compensation.setId(snowflakeIdUtil.nextId());
                compensation.setOrderNo(orderNo);
                if (order.getUserId() != null) {
                    compensation.setUserId(order.getUserId());
                }
                if (order.getSkuId() != null) {
                    compensation.setSkuId(order.getSkuId());
                }
                compensation.setCompensationType(1);
                compensation.setStatus(0);
                compensation.setCreateTime(now);
                compensation.setUpdateTime(now);
                
                // 序列化 orderDTO 作为补偿数据
                compensation.setCompensationData(objectMapper.writeValueAsString(orderDTO));
                compensations.add(compensation);
            } catch (Exception e) {
                log.error("构造批量订单实体失败, OrderNo: {}", orderDTO.getOrderNo(), e);
            }
        }

        if (!orders.isEmpty()) {
            try {
                orderService.saveOrderBatch(orders, null, compensations);
                if (log.isDebugEnabled()) {
                    log.debug("成功批量入库 {} 个订单", orders.size());
                }
                
                // 更新 Redis 状态缓存
                for (OrderDTO orderDTO : batch) {
                    try {
                        String orderKey = RedisKeyUtil.getOrderStatusKey(orderDTO.getOrderNo());
                        orderDTO.setStatus(1); // 已完成持久化
                        redisTemplate.opsForValue().set(orderKey, objectMapper.writeValueAsString(orderDTO), 5, TimeUnit.MINUTES);
                    } catch (Exception e) {
                        log.error("更新订单状态缓存失败，订单号: {}", orderDTO.getOrderNo(), e);
                    }
                }
            } catch (Exception e) {
                log.error("执行批量持久化失败", e);
            }
        }
    }

    private void processSingleOrder(OrderDTO orderDTO) {
        List<OrderDTO> singleBatch = new ArrayList<>();
        singleBatch.add(orderDTO);
        processBatch(singleBatch);
    }
}
