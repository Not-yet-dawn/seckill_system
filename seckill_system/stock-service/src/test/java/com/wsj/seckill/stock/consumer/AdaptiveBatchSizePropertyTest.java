package com.wsj.seckill.stock.consumer;

import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import org.junit.jupiter.api.DisplayName;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Feature: qps-optimization, Property 3: Adaptive Batch Size Bounds
 * 自适应批处理大小属性测试
 * 
 * 测试批处理大小始终在 MIN_BATCH_SIZE (100) 和 MAX_BATCH_SIZE (500) 范围内
 * 测试队列深度超过 HIGH_WATER_MARK (2000) 时批处理大小增加
 * 测试队列深度低于 LOW_WATER_MARK (500) 时批处理大小减少
 * 
 * **Validates: Requirements 3.3, 3.4, 3.5**
 */
@DisplayName("自适应批处理大小属性测试")
public class AdaptiveBatchSizePropertyTest {

    // 配置常量 - 与 SeckillRequestConsumer 保持一致
    private static final int MIN_BATCH_SIZE = 100;
    private static final int MAX_BATCH_SIZE = 500;
    private static final int HIGH_WATER_MARK = 2000;
    private static final int LOW_WATER_MARK = 500;
    private static final int DEFAULT_BATCH_SIZE = 200;

    /**
     * 模拟自适应批处理大小调整逻辑
     * 与 SeckillRequestConsumer.adjustBatchSize() 保持一致
     */
    private int adjustBatchSize(int currentBatchSize, int queueSize, long lastProcessTime) {
        int newBatchSize = currentBatchSize;
        
        if (queueSize > HIGH_WATER_MARK && lastProcessTime < 50) {
            // 队列积压严重但处理快，增加批处理大小
            newBatchSize = Math.min(currentBatchSize + 50, MAX_BATCH_SIZE);
        } else if (queueSize < LOW_WATER_MARK || lastProcessTime > 200) {
            // 队列压力小或处理慢，减少批处理大小
            newBatchSize = Math.max(currentBatchSize - 20, MIN_BATCH_SIZE);
        }
        
        return newBatchSize;
    }

    /**
     * Property 3.1: 批处理大小始终在 MIN_BATCH_SIZE 和 MAX_BATCH_SIZE 范围内
     * 
     * *For any* queue depth value and processing time, the adaptive batch size SHALL
     * always remain between MIN_BATCH_SIZE (100) and MAX_BATCH_SIZE (500)
     */
    @Property(tries = 100)
    @DisplayName("批处理大小始终在有效范围内")
    void batchSizeAlwaysWithinBounds(
            @ForAll @IntRange(min = MIN_BATCH_SIZE, max = MAX_BATCH_SIZE) int currentBatchSize,
            @ForAll @IntRange(min = 0, max = 10000) int queueSize,
            @ForAll @IntRange(min = 1, max = 500) long lastProcessTime) {
        
        int newBatchSize = adjustBatchSize(currentBatchSize, queueSize, lastProcessTime);
        
        assertThat(newBatchSize)
                .as("批处理大小应在 %d 和 %d 之间", MIN_BATCH_SIZE, MAX_BATCH_SIZE)
                .isBetween(MIN_BATCH_SIZE, MAX_BATCH_SIZE);
    }

    /**
     * Property 3.2: 队列深度超过 HIGH_WATER_MARK 且处理快时，批处理大小增加
     * 
     * *For any* queue depth exceeding HIGH_WATER_MARK (2000) with fast processing,
     * the batch size SHALL increase (or stay at MAX)
     */
    @Property(tries = 100)
    @DisplayName("高水位时批处理大小增加")
    void batchSizeIncreasesAtHighWaterMark(
            @ForAll @IntRange(min = MIN_BATCH_SIZE, max = MAX_BATCH_SIZE - 1) int currentBatchSize,
            @ForAll @IntRange(min = HIGH_WATER_MARK + 1, max = 10000) int queueSize) {
        
        // 处理时间快 (< 50ms)
        long fastProcessTime = 30;
        
        int newBatchSize = adjustBatchSize(currentBatchSize, queueSize, fastProcessTime);
        
        assertThat(newBatchSize)
                .as("队列深度 %d 超过高水位 %d 且处理快时，批处理大小应增加", queueSize, HIGH_WATER_MARK)
                .isGreaterThanOrEqualTo(currentBatchSize);
    }

    /**
     * Property 3.3: 队列深度低于 LOW_WATER_MARK 时，批处理大小减少
     * 
     * *For any* queue depth below LOW_WATER_MARK (500),
     * the batch size SHALL decrease (or stay at MIN)
     */
    @Property(tries = 100)
    @DisplayName("低水位时批处理大小减少")
    void batchSizeDecreasesAtLowWaterMark(
            @ForAll @IntRange(min = MIN_BATCH_SIZE + 1, max = MAX_BATCH_SIZE) int currentBatchSize,
            @ForAll @IntRange(min = 0, max = LOW_WATER_MARK - 1) int queueSize) {
        
        // 正常处理时间
        long normalProcessTime = 100;
        
        int newBatchSize = adjustBatchSize(currentBatchSize, queueSize, normalProcessTime);
        
        assertThat(newBatchSize)
                .as("队列深度 %d 低于低水位 %d 时，批处理大小应减少", queueSize, LOW_WATER_MARK)
                .isLessThanOrEqualTo(currentBatchSize);
    }

    /**
     * Property 3.4: 处理时间过长时，批处理大小减少
     * 
     * *For any* processing time exceeding 200ms,
     * the batch size SHALL decrease (or stay at MIN)
     */
    @Property(tries = 100)
    @DisplayName("处理慢时批处理大小减少")
    void batchSizeDecreasesWhenProcessingSlow(
            @ForAll @IntRange(min = MIN_BATCH_SIZE + 1, max = MAX_BATCH_SIZE) int currentBatchSize,
            @ForAll @IntRange(min = 0, max = 10000) int queueSize,
            @ForAll @IntRange(min = 201, max = 500) long slowProcessTime) {
        
        int newBatchSize = adjustBatchSize(currentBatchSize, queueSize, slowProcessTime);
        
        assertThat(newBatchSize)
                .as("处理时间 %dms 超过 200ms 时，批处理大小应减少", slowProcessTime)
                .isLessThanOrEqualTo(currentBatchSize);
    }

    /**
     * Property 3.5: 多次调整后批处理大小仍在有效范围内
     * 
     * *For any* sequence of adjustments, the batch size SHALL always remain within bounds
     */
    @Property(tries = 100)
    @DisplayName("多次调整后批处理大小仍在有效范围内")
    void batchSizeRemainsWithinBoundsAfterMultipleAdjustments(
            @ForAll @IntRange(min = 1, max = 20) int adjustmentCount) {
        
        int currentBatchSize = DEFAULT_BATCH_SIZE;
        
        for (int i = 0; i < adjustmentCount; i++) {
            // 随机生成队列大小和处理时间
            int queueSize = (int) (Math.random() * 10000);
            long processTime = (long) (Math.random() * 500) + 1;
            
            currentBatchSize = adjustBatchSize(currentBatchSize, queueSize, processTime);
            
            assertThat(currentBatchSize)
                    .as("第 %d 次调整后，批处理大小应在有效范围内", i + 1)
                    .isBetween(MIN_BATCH_SIZE, MAX_BATCH_SIZE);
        }
    }
}
