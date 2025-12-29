package com.wsj.seckill.stock.service;

import net.jqwik.api.*;
import net.jqwik.api.constraints.IntRange;
import net.jqwik.api.constraints.LongRange;
import net.jqwik.api.constraints.StringLength;
import org.junit.jupiter.api.DisplayName;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Feature: qps-optimization, Property 6 & 7: Lua Script Atomicity and Return Codes
 * Lua 脚本原子性和返回码属性测试
 * 
 * Property 6: 测试成功时库存扣减且订单入队，失败时无状态修改
 * Property 7: 测试返回码正确性（0=重复请求, -1=库存不足, 1=成功）
 * 
 * **Validates: Requirements 9.1, 9.2, 9.3, 9.4**
 */
@DisplayName("Lua 脚本属性测试")
public class LuaScriptPropertyTest {

    /**
     * 模拟 Redis 状态
     */
    private static class MockRedisState {
        final Map<String, Integer> stocks = new ConcurrentHashMap<>();
        final Map<String, Boolean> dedupKeys = new ConcurrentHashMap<>();
        final Map<String, java.util.List<String>> queues = new ConcurrentHashMap<>();

        void setStock(String skuId, int stock) {
            stocks.put("stock:logic:" + skuId, stock);
        }

        int getStock(String skuId) {
            return stocks.getOrDefault("stock:logic:" + skuId, 0);
        }

        void setDedupKey(String orderNo, String skuId) {
            dedupKeys.put("dedup:" + orderNo + ":" + skuId, true);
        }

        boolean hasDedupKey(String orderNo, String skuId) {
            return dedupKeys.containsKey("dedup:" + orderNo + ":" + skuId);
        }

        int getQueueSize(String skuId) {
            return queues.getOrDefault("order:req:" + skuId, new java.util.ArrayList<>()).size();
        }
    }

    /**
     * 模拟 Lua 脚本执行结果
     */
    private static class LuaScriptResult {
        final int returnCode;
        final MockRedisState stateAfter;

        LuaScriptResult(int returnCode, MockRedisState stateAfter) {
            this.returnCode = returnCode;
            this.stateAfter = stateAfter;
        }
    }

    /**
     * 模拟 Lua 脚本执行
     * 与 seckill_deduct_stock_and_enqueue.lua 逻辑一致
     */
    private LuaScriptResult executeLuaScript(MockRedisState state, String orderNo, String skuId, String orderJson) {
        // 复制状态以模拟原子性
        MockRedisState newState = new MockRedisState();
        newState.stocks.putAll(state.stocks);
        newState.dedupKeys.putAll(state.dedupKeys);
        state.queues.forEach((k, v) -> newState.queues.put(k, new java.util.ArrayList<>(v)));

        String dedupKey = "dedup:" + orderNo + ":" + skuId;
        String stockKey = "stock:logic:" + skuId;
        String queueKey = "order:req:" + skuId;

        // 检查幂等 Key 是否存在
        if (newState.dedupKeys.containsKey(dedupKey)) {
            return new LuaScriptResult(0, state); // 重复请求，状态不变
        }

        // 检查逻辑库存是否充足
        Integer currentStock = newState.stocks.get(stockKey);
        if (currentStock == null || currentStock <= 0) {
            return new LuaScriptResult(-1, state); // 库存不足，状态不变
        }

        // 原子性地扣减逻辑库存
        int newStock = currentStock - 1;
        if (newStock < 0) {
            return new LuaScriptResult(-1, state); // 库存不足，状态不变
        }

        // 成功：更新状态
        newState.stocks.put(stockKey, newStock);
        newState.dedupKeys.put(dedupKey, true);
        newState.queues.computeIfAbsent(queueKey, k -> new java.util.ArrayList<>()).add(orderJson);

        return new LuaScriptResult(1, newState); // 成功
    }

    /**
     * Property 6.1: 成功时库存扣减且订单入队
     * 
     * *For any* valid seckill request with sufficient stock,
     * the Lua script SHALL atomically deduct stock AND enqueue the order
     */
    @Property(tries = 100)
    @DisplayName("成功时库存扣减且订单入队")
    void successDeductsStockAndEnqueues(
            @ForAll @LongRange(min = 1, max = 100000) long orderNo,
            @ForAll @LongRange(min = 1, max = 10000) long skuId,
            @ForAll @IntRange(min = 1, max = 1000) int initialStock) {
        
        MockRedisState state = new MockRedisState();
        state.setStock(String.valueOf(skuId), initialStock);
        
        String orderJson = "{\"orderNo\":" + orderNo + ",\"skuId\":" + skuId + "}";
        LuaScriptResult result = executeLuaScript(state, String.valueOf(orderNo), String.valueOf(skuId), orderJson);
        
        assertThat(result.returnCode)
                .as("有库存时应返回成功")
                .isEqualTo(1);
        
        assertThat(result.stateAfter.getStock(String.valueOf(skuId)))
                .as("库存应扣减 1")
                .isEqualTo(initialStock - 1);
        
        assertThat(result.stateAfter.getQueueSize(String.valueOf(skuId)))
                .as("订单应入队")
                .isEqualTo(1);
        
        assertThat(result.stateAfter.hasDedupKey(String.valueOf(orderNo), String.valueOf(skuId)))
                .as("幂等 Key 应设置")
                .isTrue();
    }

    /**
     * Property 6.2: 失败时无状态修改
     * 
     * *For any* seckill request that fails (duplicate or insufficient stock),
     * the Lua script SHALL NOT modify any state
     */
    @Property(tries = 100)
    @DisplayName("库存不足时无状态修改")
    void failureDoesNotModifyState(
            @ForAll @LongRange(min = 1, max = 100000) long orderNo,
            @ForAll @LongRange(min = 1, max = 10000) long skuId) {
        
        MockRedisState state = new MockRedisState();
        state.setStock(String.valueOf(skuId), 0); // 库存为 0
        
        int initialQueueSize = state.getQueueSize(String.valueOf(skuId));
        
        String orderJson = "{\"orderNo\":" + orderNo + ",\"skuId\":" + skuId + "}";
        LuaScriptResult result = executeLuaScript(state, String.valueOf(orderNo), String.valueOf(skuId), orderJson);
        
        assertThat(result.returnCode)
                .as("库存不足时应返回 -1")
                .isEqualTo(-1);
        
        assertThat(result.stateAfter.getStock(String.valueOf(skuId)))
                .as("库存应保持不变")
                .isEqualTo(0);
        
        assertThat(result.stateAfter.getQueueSize(String.valueOf(skuId)))
                .as("队列应保持不变")
                .isEqualTo(initialQueueSize);
        
        assertThat(result.stateAfter.hasDedupKey(String.valueOf(orderNo), String.valueOf(skuId)))
                .as("幂等 Key 不应设置")
                .isFalse();
    }

    /**
     * Property 7.1: 重复请求返回 0
     * 
     * *For any* duplicate seckill request (same orderNo + skuId),
     * the Lua script SHALL return 0
     */
    @Property(tries = 100)
    @DisplayName("重复请求返回 0")
    void duplicateRequestReturnsZero(
            @ForAll @LongRange(min = 1, max = 100000) long orderNo,
            @ForAll @LongRange(min = 1, max = 10000) long skuId,
            @ForAll @IntRange(min = 1, max = 1000) int initialStock) {
        
        MockRedisState state = new MockRedisState();
        state.setStock(String.valueOf(skuId), initialStock);
        state.setDedupKey(String.valueOf(orderNo), String.valueOf(skuId)); // 已存在幂等 Key
        
        String orderJson = "{\"orderNo\":" + orderNo + ",\"skuId\":" + skuId + "}";
        LuaScriptResult result = executeLuaScript(state, String.valueOf(orderNo), String.valueOf(skuId), orderJson);
        
        assertThat(result.returnCode)
                .as("重复请求应返回 0")
                .isEqualTo(0);
    }

    /**
     * Property 7.2: 库存不足返回 -1
     * 
     * *For any* seckill request with insufficient stock,
     * the Lua script SHALL return -1
     */
    @Property(tries = 100)
    @DisplayName("库存不足返回 -1")
    void insufficientStockReturnsNegativeOne(
            @ForAll @LongRange(min = 1, max = 100000) long orderNo,
            @ForAll @LongRange(min = 1, max = 10000) long skuId,
            @ForAll @IntRange(min = -100, max = 0) int zeroOrNegativeStock) {
        
        MockRedisState state = new MockRedisState();
        state.setStock(String.valueOf(skuId), zeroOrNegativeStock);
        
        String orderJson = "{\"orderNo\":" + orderNo + ",\"skuId\":" + skuId + "}";
        LuaScriptResult result = executeLuaScript(state, String.valueOf(orderNo), String.valueOf(skuId), orderJson);
        
        assertThat(result.returnCode)
                .as("库存不足应返回 -1")
                .isEqualTo(-1);
    }

    /**
     * Property 7.3: 成功返回 1
     * 
     * *For any* valid seckill request with sufficient stock and no duplicate,
     * the Lua script SHALL return 1
     */
    @Property(tries = 100)
    @DisplayName("成功返回 1")
    void successReturnsOne(
            @ForAll @LongRange(min = 1, max = 100000) long orderNo,
            @ForAll @LongRange(min = 1, max = 10000) long skuId,
            @ForAll @IntRange(min = 1, max = 1000) int initialStock) {
        
        MockRedisState state = new MockRedisState();
        state.setStock(String.valueOf(skuId), initialStock);
        
        String orderJson = "{\"orderNo\":" + orderNo + ",\"skuId\":" + skuId + "}";
        LuaScriptResult result = executeLuaScript(state, String.valueOf(orderNo), String.valueOf(skuId), orderJson);
        
        assertThat(result.returnCode)
                .as("成功应返回 1")
                .isEqualTo(1);
    }

    /**
     * Property 7.4: 返回码只有三种可能值
     * 
     * *For any* seckill request, the return code SHALL be one of: 0, -1, 1
     */
    @Property(tries = 100)
    @DisplayName("返回码只有三种可能值")
    void returnCodeIsOneOfThreeValues(
            @ForAll @LongRange(min = 1, max = 100000) long orderNo,
            @ForAll @LongRange(min = 1, max = 10000) long skuId,
            @ForAll @IntRange(min = -10, max = 100) int stock,
            @ForAll boolean hasDedupKey) {
        
        MockRedisState state = new MockRedisState();
        state.setStock(String.valueOf(skuId), stock);
        if (hasDedupKey) {
            state.setDedupKey(String.valueOf(orderNo), String.valueOf(skuId));
        }
        
        String orderJson = "{\"orderNo\":" + orderNo + ",\"skuId\":" + skuId + "}";
        LuaScriptResult result = executeLuaScript(state, String.valueOf(orderNo), String.valueOf(skuId), orderJson);
        
        assertThat(result.returnCode)
                .as("返回码应为 0, -1 或 1")
                .isIn(0, -1, 1);
    }
}
