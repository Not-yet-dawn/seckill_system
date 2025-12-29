package com.wsj.seckill.payment.config;

import com.wsj.seckill.common.util.FastJsonRedisSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;

/**
 * Payment服务专用的Redis配置类
 * 提供RedisTemplate Bean定义，以满足CacheConsistencyChecker的依赖注入需求
 */
@Configuration
public class PaymentRedisConfig {

    /**
     * RedisTemplate配置
     * 
     * @return RedisTemplate实例
     */
    @Bean
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        
        // 设置连接工厂
        template.setConnectionFactory(connectionFactory);
        
        FastJsonRedisSerializer<Object> fastJsonRedisSerializer = new FastJsonRedisSerializer<>(Object.class);
        
        // 设置key的序列化方式
        template.setKeySerializer(new StringRedisSerializer());
        // 设置value的序列化方式
        template.setValueSerializer(fastJsonRedisSerializer);
        // 设置hashKey的序列化方式
        template.setHashKeySerializer(new StringRedisSerializer());
        // 设置hashValue的序列化方式
        template.setHashValueSerializer(fastJsonRedisSerializer);
        
        return template;
    }
}