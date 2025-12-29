package com.wsj.seckill.common.util;

import java.util.concurrent.locks.LockSupport;
import lombok.extern.slf4j.Slf4j;

/**
 * Twitter Snowflake ID 生成器
 * 用于生成分布式系统中唯一的、有序的64位ID
 * 64位ID结构：1位符号位 + 41位时间戳 + 10位机器标识 + 12位序列号
 */
@Slf4j
public class SnowflakeIdUtil {
    
    /**
     * 起始时间戳 (2022-01-01)
     * 用于计算相对于起始时间的毫秒数
     */
    private final static long START_TIMESTAMP = 1640995200000L;
    
    /**
     * 序列号位数（12位，支持每毫秒4096个ID）
     */
    private final static long SEQUENCE_BIT = 12;
    
    /**
     * 机器标识位数（10位，支持1024台机器）
     */
    private final static long MACHINE_BIT = 10;
    
    /**
     * 序列号最大值（4095）
     */
    private final static long MAX_SEQUENCE = ~(-1L << SEQUENCE_BIT);
    
    /**
     * 机器标识最大值（1023）
     */
    private final static long MAX_MACHINE_NUM = ~(-1L << MACHINE_BIT);
    
    /**
     * 机器标识左移位数（12位）
     */
    private final static long MACHINE_LEFT = SEQUENCE_BIT;
    
    /**
     * 时间戳左移位数（22位）
     */
    private final static long TIMESTAMP_LEFT = SEQUENCE_BIT + MACHINE_BIT;
    
    /**
     * 机器ID，用于区分不同的服务器实例
     */
    private final long machineId;
    
    /**
     * 序列号，用于同一毫秒内的不同ID
     */
    private long sequence = 0L;
    
    /**
     * 上一次生成ID的时间戳，用于防止时钟回拨
     */
    private long lastTimestamp = -1L;
    
    /**
     * 构造函数
     * @param machineId 机器ID，范围0-1023
     * @throws IllegalArgumentException 如果机器ID超出范围
     */
    public SnowflakeIdUtil(long machineId) {
        if (machineId > MAX_MACHINE_NUM || machineId < 0) {
            throw new IllegalArgumentException("machineId must be between 0 and " + MAX_MACHINE_NUM);
        }
        this.machineId = machineId;
    }
    
    /**
     * 生成下一个唯一ID
     * 线程安全的方法，确保在多线程环境下ID的唯一性
     * @return 生成的64位唯一ID
     */
    public synchronized long nextId() {
        long currTimestamp = getNewTimestamp();
        
        // 处理时钟回拨问题
        if (currTimestamp < lastTimestamp) {
            long offset = lastTimestamp - currTimestamp;
            if (offset <= 100) { 
                // 允许100毫秒以内的时钟回拨，通过等待时钟追赶上
                while (currTimestamp < lastTimestamp) {
                    // 使用LockSupport.parkNanos进行高精度等待，1毫秒=1,000,000纳秒
                    LockSupport.parkNanos(1000000L); 
                    currTimestamp = getNewTimestamp();
                }
            } else {
                // 时钟回拨超过100毫秒，抛出异常
                log.error("Clock moved backwards too much: {}ms", offset);
                throw new RuntimeException("Clock moved backwards. Refusing to generate id");
            }
        }
        
        if (currTimestamp == lastTimestamp) {
            // 相同毫秒内，序列号自增
            sequence = (sequence + 1) & MAX_SEQUENCE;
            // 同一毫秒的序列数已经达到最大（4096个）
            if (sequence == 0L) {
                // 等待下一毫秒
                currTimestamp = getNextMill();
            }
        } else {
            // 不同毫秒内，序列号置为0
            sequence = 0L;
        }
        
        lastTimestamp = currTimestamp;
        
        // 组合各部分生成最终ID
        return (currTimestamp - START_TIMESTAMP) << TIMESTAMP_LEFT // 时间戳部分
                | machineId << MACHINE_LEFT                       // 机器标识部分
                | sequence;                                       // 序列号部分
    }

    /**
     * 生成下一个订单ID
     * 这是nextId()方法的别名，用于生成订单ID
     * @return 订单ID
     */
    public long nextOrderId() {
        return nextId();
    }

    /**
     * 生成下一个用户ID
     * 这是nextId()方法的别名，用于生成用户ID
     * @return 用户ID
     */
    public long nextUserId() {
        return nextId();
    }

    /**
     * 生成下一个库存操作ID
     * 这是nextId()方法的别名，用于生成库存操作ID
     * @return 库存操作ID
     */
    public long nextStockOperationId() {
        return nextId();
    }
    
    /**
     * 获取下一个毫秒时间戳
     * 当当前毫秒的序列号用尽时，等待到下一毫秒
     * @return 下一个毫秒的时间戳
     */
    private long getNextMill() {
        long mill = getNewTimestamp();
        while (mill <= lastTimestamp) {
            mill = getNewTimestamp();
        }
        return mill;
    }
    
    /**
     * 获取当前时间戳
     * @return 当前系统时间戳（毫秒）
     */
    private long getNewTimestamp() {
        return System.currentTimeMillis();
    }
}
