package com.wsj.seckill.auth.util;

import com.wsj.seckill.common.util.RedisKeyUtil;
import com.wsj.seckill.common.util.SnowflakeIdUtil;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;

/**
 * Snowflake ID 生成工具：支持 Redis 预生成
 * 
 * 封装了通用的 SnowflakeIdUtil，并增加了 Redis 预生成逻辑
 */
@Component("authSnowflakeIdUtil")
public class AuthSnowflakeIdUtil {
    
    @Value(value = "${snowflake.workerId:1}")
    private long workerId = 1;
    
    @Value(value = "${snowflake.datacenterId:1}")
    private long datacenterId = 1;
    
    private SnowflakeIdUtil commonIdWorker;
    private final RedisTemplate<String, String> redisTemplate;

    public AuthSnowflakeIdUtil(RedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }
    
    @PostConstruct
    public void init() {
        // 使用 workerId 和 datacenterId 的组合作为 common SnowflakeIdUtil 的 machineId
        // 注意：common 版本只接受一个 long machineId
        // 这里简单处理：(datacenterId << 5) | workerId
        this.commonIdWorker = new SnowflakeIdUtil((datacenterId << 5) | workerId);
    }

    public Long nextId() {
        // 默认使用用户ID键名
        String id = redisTemplate.opsForList().rightPop(RedisKeyUtil.getUserIdsKey());
        return id != null ? Long.parseLong(id) : commonIdWorker.nextId();
    }
    
    /**
     * 生成用户ID
     * @return 用户ID
     */
    public Long nextUserId() {
        String id = redisTemplate.opsForList().rightPop(RedisKeyUtil.getUserIdsKey());
        return id != null ? Long.parseLong(id) : commonIdWorker.nextId();
    }
    
    /**
     * 生成订单ID
     * @return 订单ID
     */
    public Long nextOrderId() {
        String id = redisTemplate.opsForList().rightPop(RedisKeyUtil.getOrderIdsKey());
        return id != null ? Long.parseLong(id) : commonIdWorker.nextId();
    }
}
