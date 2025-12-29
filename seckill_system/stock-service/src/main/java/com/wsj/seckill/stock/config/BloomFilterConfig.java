package com.wsj.seckill.stock.config;

import org.redisson.api.RBloomFilter;
import org.redisson.api.RedissonClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 布隆过滤器配置类
 * 设置合理的误判率和预期元素数量，用于过滤无效的SKU ID请求
 */
@Configuration
public class BloomFilterConfig {

    /**
     * 布隆过滤器名称
     */
    private static final String BLOOM_FILTER_NAME = "seckill:bloom:sku";
    
    /**
     * 预期元素数量
     */
    private static final long EXPECTED_ELEMENTS = 10000;
    
    /**
     * 误判率
     */
    private static final double FALSE_PROBABILITY = 0.001;

    /**
     * 配置布隆过滤器
     * @param redissonClient Redisson客户端
     * @return 配置好的布隆过滤器
     */
    @Bean
    public RBloomFilter<String> skuBloomFilter(RedissonClient redissonClient) {
        // 获取或创建布隆过滤器
        RBloomFilter<String> bloomFilter = redissonClient.getBloomFilter(BLOOM_FILTER_NAME);
        
        // 初始化布隆过滤器，设置预期元素数量和误判率
        bloomFilter.tryInit(EXPECTED_ELEMENTS, FALSE_PROBABILITY);
        
        return bloomFilter;
    }
}
