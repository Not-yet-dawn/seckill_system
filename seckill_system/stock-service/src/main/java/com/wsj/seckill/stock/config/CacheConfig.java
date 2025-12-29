package com.wsj.seckill.stock.config;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.wsj.seckill.common.dto.SkuDTO;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

@Configuration
public class CacheConfig {

    @Bean("skuLocalCache")
    public Cache<Long, SkuDTO> skuLocalCache() {
        return Caffeine.newBuilder()
                .initialCapacity(1000)
                .maximumSize(10000)      // 缓存10000个商品
                .expireAfterWrite(5, TimeUnit.MINUTES)  // 5分钟过期
                .recordStats()
                .build();
    }
}
