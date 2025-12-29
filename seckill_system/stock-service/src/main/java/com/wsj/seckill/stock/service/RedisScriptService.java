package com.wsj.seckill.stock.service;

import com.wsj.seckill.common.util.RedisKeyUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class RedisScriptService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private final DefaultRedisScript<Long> deductStockAndEnqueueScript;

    public RedisScriptService() {
        // 初始化Lua脚本
        deductStockAndEnqueueScript = new DefaultRedisScript<>();
        deductStockAndEnqueueScript.setLocation(new ClassPathResource("redis-scripts/seckill_deduct_stock_and_enqueue.lua"));
        deductStockAndEnqueueScript.setResultType(Long.class);
    }

    /**
     * 执行秒杀扣减库存并入队的原子操作
     * 
     * @param skuId SKU ID
     * @param orderJson 订单JSON字符串
     * @param dedupKeyTTL 幂等Key的过期时间（秒）
     * @return 执行结果：1-成功，0-重复请求，-1-库存不足
     */
    public Long executeDeductStockAndEnqueue(String skuId, String orderJson, int dedupKeyTTL) {
        // 从orderJson中提取orderNo生成dedupKey
        String orderNo = extractOrderNoFromJson(orderJson);
        String dedupKey = RedisKeyUtil.getDedupKey(orderNo, skuId);
        
        // 构造Lua脚本需要的KEYS参数
        List<String> keys = new ArrayList<>();
        keys.add(dedupKey); // 幂等Key
        keys.add(RedisKeyUtil.getSkuStockKey(skuId)); // 逻辑库存Key
        keys.add(RedisKeyUtil.getOrderRequestQueueKey(skuId)); // 订单请求队列Key

        // 构造Lua脚本需要的ARGV参数
        List<String> args = new ArrayList<>();
        args.add(String.valueOf(dedupKeyTTL)); // 幂等Key过期时间
        args.add(orderJson); // 订单JSON

        // 执行Lua脚本
        return stringRedisTemplate.execute(deductStockAndEnqueueScript, keys, (Object[]) args.toArray());
    }
    
    /**
     * 从订单JSON中提取订单号
     * @param orderJson 订单JSON字符串
     * @return 订单号
     */
    private String extractOrderNoFromJson(String orderJson) {
        // 简单实现：从JSON字符串中提取orderNo
        // 更好的方式是使用JSON解析库，但为了避免引入新依赖，这里使用字符串处理
        int orderNoStart = orderJson.indexOf("\"orderNo\":") + 11;
        int orderNoEnd = orderJson.indexOf(",", orderNoStart);
        if (orderNoEnd == -1) {
            orderNoEnd = orderJson.indexOf("}", orderNoStart);
        }
        return orderJson.substring(orderNoStart, orderNoEnd).replaceAll("\"", "");
    }
}