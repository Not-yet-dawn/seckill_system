package com.wsj.seckill.stock.consumer;

import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.stock.service.StockService;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.data.redis.core.StringRedisTemplate;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 秒杀请求消费者：监听 ORDER_CREATE_TOPIC，处理下单请求
 * 优化：引入本地队列实现库存冻结的批量处理
 */
@Slf4j
@Service
@RocketMQMessageListener(
    topic = "ORDER_CREATE_TOPIC", 
    consumerGroup = "seckill_stock_consumer_group",
    consumeThreadNumber = 100,            // 优化：适配1000用户并发 (原 20)
    consumeThreadMax = 200                // 优化：适配1000用户并发 (原 64)
)
public class SeckillRequestConsumer implements RocketMQListener<OrderDTO> {

    @Autowired
    private StockService stockService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    // 本地缓冲队列 - 优化：适配1000用户并发 (原 5000)
    private final BlockingQueue<OrderDTO> requestQueue = new LinkedBlockingQueue<>(20000);
    private final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(8);  // 优化：适配1000用户并发 (原 4)
    private static final int BATCH_SIZE = 1000;           // 优化：适配1000用户并发 (原 200)
    private static final long FLUSH_INTERVAL_MS = 2;     // 优化：适配1000用户并发 (原 5)
    
    // 自适应批处理参数 - 优化：适配1000用户并发
    private volatile int currentBatchSize = BATCH_SIZE;
    private volatile long lastProcessTime = System.currentTimeMillis();
    private static final int MIN_BATCH_SIZE = 500;       // 优化：适配1000用户并发 (原 100)
    private static final int MAX_BATCH_SIZE = 5000;       // 优化：适配1000用户并发 (原 500)
    
    // 自适应阈值 - 优化：适配1000用户并发
    private static final int HIGH_WATER_MARK = 10000;     // 高水位阈值 (原 2000)
    private static final int LOW_WATER_MARK = 2000;       // 低水位阈值 (原 500)

    private static final int MAX_RETRY_COUNT = 3;

    @Override
    public void onMessage(OrderDTO orderDTO) {
        if (orderDTO == null) {
            return;
        }

        // 放入本地缓冲队列
        if (!requestQueue.offer(orderDTO)) {
            log.warn("库存冻结本地队列已满，直接同步处理: {}", orderDTO.getOrderNo());
            retryProcess(() -> stockService.freezeStock(orderDTO.getSkuId(), orderDTO.getQuantity(), orderDTO.getOrderNo()), "单条库存冻结", orderDTO);
        }
    }

    private void flushRequests() {
        try {
            // 自适应批处理大小调整
            adjustBatchSize();
            
            List<OrderDTO> batch = new ArrayList<>(currentBatchSize);
            requestQueue.drainTo(batch, currentBatchSize);
            if (batch.isEmpty()) {
                return;
            }

            long startTime = System.currentTimeMillis();
            if (log.isDebugEnabled()) {
                log.debug("开始批量处理库存冻结，批次大小: {}", batch.size());
            }
            retryProcess(() -> {
                stockService.freezeStockBatch(batch);
                return true;
            }, "批量库存冻结");
            
            lastProcessTime = System.currentTimeMillis() - startTime;
        } catch (Exception e) {
            log.error("批量处理库存冻结异常", e);
        }
    }
    
    /**
     * 基于系统负载自适应调整批处理大小
     * 优化：使用配置的高低水位阈值
     */
    private void adjustBatchSize() {
        int queueSize = requestQueue.size();
        
        // 根据队列大小和处理时间动态调整批处理大小
        if (queueSize > HIGH_WATER_MARK && lastProcessTime < 50) {
            // 队列积压严重但处理快，增加批处理大小
            currentBatchSize = Math.min(currentBatchSize + 50, MAX_BATCH_SIZE);
        } else if (queueSize < LOW_WATER_MARK || lastProcessTime > 200) {
            // 队列压力小或处理慢，减少批处理大小
            currentBatchSize = Math.max(currentBatchSize - 20, MIN_BATCH_SIZE);
        }
        
        if (log.isDebugEnabled() && currentBatchSize != BATCH_SIZE) {
            log.debug("自适应调整批处理大小: {} -> {}, 队列大小: {}, 上次处理时间: {}ms", 
                     BATCH_SIZE, currentBatchSize, queueSize, lastProcessTime);
        }
    }

    /**
     * 带指数退避的重试处理
     * 重试间隔：100ms, 200ms, 300ms (指数退避)
     * 最大重试次数：3
     * 重试失败后创建补偿记录
     */
    private void retryProcess(Callable<Boolean> callable, String actionName) {
        retryProcess(callable, actionName, null);
    }
    
    private void retryProcess(Callable<Boolean> callable, String actionName, OrderDTO orderDTO) {
        int retryCount = 0;
        boolean success = false;
        while (retryCount < MAX_RETRY_COUNT && !success) {
            try {
                success = callable.call();
                if (!success) {
                    retryCount++;
                    if (retryCount < MAX_RETRY_COUNT) {
                        Thread.sleep(100L * retryCount); // 指数退避: 100ms, 200ms, 300ms
                    }
                }
            } catch (Exception e) {
                retryCount++;
                log.warn("{} 失败，重试次数: {}, 错误: {}", actionName, retryCount, e.getMessage());
                if (retryCount < MAX_RETRY_COUNT) {
                    try {
                        Thread.sleep(100L * retryCount); // 指数退避: 100ms, 200ms, 300ms
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
        }
        if (!success) {
            log.error("{} 最终失败，达到最大重试次数: {}", actionName, MAX_RETRY_COUNT);
            // 重试失败后创建补偿记录
            if (orderDTO != null) {
                try {
                    stockService.createCompensation(orderDTO);
                    log.info("已创建补偿记录，订单号: {}", orderDTO.getOrderNo());
                } catch (Exception e) {
                    log.error("创建补偿记录失败，订单号: {}", orderDTO.getOrderNo(), e);
                }
            }
        }
    }

    @PostConstruct
    public void init() {
        scheduler.scheduleWithFixedDelay(this::flushRequests, FLUSH_INTERVAL_MS, FLUSH_INTERVAL_MS, TimeUnit.MILLISECONDS);
        log.info("秒杀请求消费者初始化完成，BatchSize: {}, Interval: {}ms, 自适应批处理已启用", BATCH_SIZE, FLUSH_INTERVAL_MS);
    }

    @PreDestroy
    public void destroy() {
        scheduler.shutdown();
        flushRequests(); // 退出前最后刷新一次
        log.info("秒杀请求消费者销毁完成");
    }
}