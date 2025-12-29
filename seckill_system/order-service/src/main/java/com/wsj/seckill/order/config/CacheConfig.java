package com.wsj.seckill.order.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.wsj.seckill.common.dto.SkuDTO;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class CacheConfig {

    @Bean("skuCache")
    public Cache<Long, SkuDTO> skuCache() {
        return Caffeine.newBuilder()
                .initialCapacity(1000)
                .maximumSize(10000)      // 缓存10000个商品
                .expireAfterWrite(5, TimeUnit.MINUTES)  // 5分钟过期
                .recordStats()
                .build();
    }

    @Bean("activityCache")
    public Cache<Long, Boolean> activityCache() {
        return Caffeine.newBuilder()
                .initialCapacity(500)
                .maximumSize(5000)       // 缓存5000个活动状态
                .expireAfterWrite(2, TimeUnit.MINUTES)  // 2分钟过期
                .recordStats()
                .build();
    }
}
