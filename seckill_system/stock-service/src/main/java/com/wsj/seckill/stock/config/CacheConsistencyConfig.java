package com.wsj.seckill.stock.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.List;

@Configuration
public class CacheConsistencyConfig {

    @Bean(name = "stockUpdateScript")
    @SuppressWarnings("unchecked")
    public DefaultRedisScript<List<Object>> stockUpdateScript() {
        DefaultRedisScript<List<Object>> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("lua/update_stock.lua"));
        script.setResultType((Class<List<Object>>) (Class<?>) List.class);
        return script;
    }

    @Bean(name = "stockRollbackScript")
    @SuppressWarnings("unchecked")
    public DefaultRedisScript<List<Object>> stockRollbackScript() {
        DefaultRedisScript<List<Object>> script = new DefaultRedisScript<>();
        script.setLocation(new ClassPathResource("lua/rollback_stock.lua"));
        script.setResultType((Class<List<Object>>) (Class<?>) List.class);
        return script;
    }
}
