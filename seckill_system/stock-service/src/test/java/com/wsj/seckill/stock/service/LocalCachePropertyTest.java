package com.wsj.seckill.stock.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.LongRange;
import org.junit.jupiter.api.DisplayName;

import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Feature: qps-optimization, Property 1: Local Cache Behavior
 * 本地缓存行为属性测试
 * 
 * 测试缓存未命中时正确填充
 * 测试缓存大小超过 10000 时正确驱逐
 * 测试库存更新时正确失效
 * 
 * **Validates: Requirements 1.3, 1.4, 1.5**
 */
@DisplayName("本地缓存行为属性测试")
public class LocalCachePropertyTest {

    // 配置常量 - 与 StockServiceImpl 保持一致
    private static final int MAXIMUM_SIZE = 10000;
    private static final long EXPIRE_AFTER_WRITE_MS = 100;

    /**
     * 创建与生产环境一致的缓存实例
     */
    private Cache<Long, Integer> createCache() {
        return Caffeine.newBuilder()
                .expireAfterWrite(EXPIRE_AFTER_WRITE_MS, TimeUnit.MILLISECONDS)
                .maximumSize(MAXIMUM_SIZE)
                .build();
    }

    /**
     * Property 1.1: 缓存未命中时正确填充
     * 
     * *For any* SKU ID and stock value, when cache miss occurs,
     * the cache SHALL be correctly populated with the loaded value
     */
    @Property(tries = 100)
    @DisplayName("缓存未命中时正确填充")
    void cacheMissCorrectlyPopulates(
            @ForAll @LongRange(min = 1, max = 100000) long skuId,
            @ForAll @IntRange(min = 0, max = 10000) int stockValue) {
        
        Cache<Long, Integer> cache = createCache();
        
        // 模拟缓存未命中时的加载逻辑
        Integer cachedValue = cache.get(skuId, key -> stockValue);
        
        assertThat(cachedValue)
                .as("缓存未命中时应正确填充值")
                .isEqualTo(stockValue);
        
        // 验证后续访问返回缓存值
        Integer secondAccess = cache.getIfPresent(skuId);
        assertThat(secondAccess)
                .as("后续访问应返回缓存值")
                .isEqualTo(stockValue);
    }

    /**
     * Property 1.2: 缓存大小超过 maximumSize 时正确驱逐
     * 
     * *For any* number of entries exceeding MAXIMUM_SIZE,
     * the cache SHALL evict entries to maintain size limit
     */
    @Property(tries = 10)
    @DisplayName("缓存大小超过限制时正确驱逐")
    void cacheEvictsWhenExceedingMaxSize(
            @ForAll @IntRange(min = 1, max = 100) int extraEntries) {
        
        Cache<Long, Integer> cache = createCache();
        
        // 填充超过最大容量的条目
        int totalEntries = MAXIMUM_SIZE + extraEntries;
        for (long i = 0; i < totalEntries; i++) {
            cache.put(i, (int) i);
        }
        
        // 触发清理
        cache.cleanUp();
        
        // 验证缓存大小不超过最大限制
        assertThat(cache.estimatedSize())
                .as("缓存大小应不超过 %d", MAXIMUM_SIZE)
                .isLessThanOrEqualTo(MAXIMUM_SIZE);
    }

    /**
     * Property 1.3: 缓存失效后返回 null
     * 
     * *For any* SKU ID, after invalidation,
     * the cache SHALL return null for that key
     */
    @Property(tries = 100)
    @DisplayName("缓存失效后返回 null")
    void cacheInvalidationWorks(
            @ForAll @LongRange(min = 1, max = 100000) long skuId,
            @ForAll @IntRange(min = 0, max = 10000) int stockValue) {
        
        Cache<Long, Integer> cache = createCache();
        
        // 先填充缓存
        cache.put(skuId, stockValue);
        assertThat(cache.getIfPresent(skuId))
                .as("缓存应包含值")
                .isEqualTo(stockValue);
        
        // 失效缓存
        cache.invalidate(skuId);
        
        // 验证失效后返回 null
        assertThat(cache.getIfPresent(skuId))
                .as("失效后应返回 null")
                .isNull();
    }

    /**
     * Property 1.4: 缓存更新正确覆盖旧值
     * 
     * *For any* SKU ID with existing cache entry,
     * updating the cache SHALL correctly overwrite the old value
     */
    @Property(tries = 100)
    @DisplayName("缓存更新正确覆盖旧值")
    void cacheUpdateOverwritesOldValue(
            @ForAll @LongRange(min = 1, max = 100000) long skuId,
            @ForAll @IntRange(min = 0, max = 10000) int oldValue,
            @ForAll @IntRange(min = 0, max = 10000) int newValue) {
        
        Cache<Long, Integer> cache = createCache();
        
        // 先填充旧值
        cache.put(skuId, oldValue);
        
        // 更新为新值
        cache.put(skuId, newValue);
        
        // 验证返回新值
        assertThat(cache.getIfPresent(skuId))
                .as("更新后应返回新值")
                .isEqualTo(newValue);
    }

    /**
     * Property 1.5: 批量失效正确清除多个条目
     * 
     * *For any* set of SKU IDs, batch invalidation
     * SHALL correctly remove all specified entries
     */
    @Property(tries = 50)
    @DisplayName("批量失效正确清除多个条目")
    void batchInvalidationWorks(
            @ForAll @IntRange(min = 1, max = 100) int entryCount) {
        
        Cache<Long, Integer> cache = createCache();
        
        // 填充多个条目
        java.util.List<Long> keys = new java.util.ArrayList<>();
        for (long i = 0; i < entryCount; i++) {
            cache.put(i, (int) i);
            keys.add(i);
        }
        
        // 批量失效
        cache.invalidateAll(keys);
        
        // 验证所有条目都被清除
        for (Long key : keys) {
            assertThat(cache.getIfPresent(key))
                    .as("批量失效后 key=%d 应返回 null", key)
                    .isNull();
        }
    }

    /**
     * Property 1.6: 缓存过期后返回 null
     * 
     * *For any* cached entry, after expiration time (100ms),
     * the cache SHALL return null
     */
    @Property(tries = 10)
    @DisplayName("缓存过期后返回 null")
    void cacheExpiresAfterTimeout(
            @ForAll @LongRange(min = 1, max = 1000) long skuId,
            @ForAll @IntRange(min = 0, max = 10000) int stockValue) throws InterruptedException {
        
        Cache<Long, Integer> cache = createCache();
        
        // 填充缓存
        cache.put(skuId, stockValue);
        assertThat(cache.getIfPresent(skuId))
                .as("缓存应包含值")
                .isEqualTo(stockValue);
        
        // 等待过期 (100ms + 50ms buffer)
        Thread.sleep(EXPIRE_AFTER_WRITE_MS + 50);
        
        // 触发清理
        cache.cleanUp();
        
        // 验证过期后返回 null
        assertThat(cache.getIfPresent(skuId))
                .as("过期后应返回 null")
                .isNull();
    }
}
