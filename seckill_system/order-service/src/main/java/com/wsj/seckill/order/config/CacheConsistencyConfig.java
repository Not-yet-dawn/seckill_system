package com.wsj.seckill.order.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.scripting.support.ResourceScriptSource;

import java.util.List;

@Configuration
public class CacheConsistencyConfig {

    @Bean(name = "cacheConsistencyScript")
    @SuppressWarnings("unchecked")
    public DefaultRedisScript<List<Object>> cacheConsistencyScript() {
        DefaultRedisScript<List<Object>> script = new DefaultRedisScript<>();
        script.setScriptSource(new ResourceScriptSource(new ClassPathResource("lua/seckill.lua")));
        script.setResultType((Class<List<Object>>) (Class<?>) List.class);
        return script;
    }
}