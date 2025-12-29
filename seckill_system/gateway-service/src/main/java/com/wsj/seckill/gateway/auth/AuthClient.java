package com.wsj.seckill.gateway.auth;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.wsj.seckill.common.dubbo.JwtAuthService;
import com.wsj.seckill.common.dto.ResultDTO;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.concurrent.TimeUnit;

/**
 * 认证客户端
 * 调用认证服务验证JWT令牌
 */
@Component
public class AuthClient {

    @DubboReference(
        protocol = "dubbo", 
        check = false, 
        timeout = 3000, 
        retries = 0, 
        loadbalance = "shortestresponse",
        connections = 100,
        async = true
    )
    private JwtAuthService jwtAuthService;

    // 使用 Caffeine 本地缓存
    private Cache<String, String> tokenCache;

    @PostConstruct
    public void init() {
        tokenCache = Caffeine.newBuilder()
                .expireAfterWrite(30, TimeUnit.MINUTES)
                .maximumSize(50000)                    // 增加缓存容量
                .initialCapacity(10000)
                .build();
    }

    public String getUserIdFromCache(String token) {
        return tokenCache.getIfPresent(token);
    }

    public void putTokenCache(String token, String userId) {
        tokenCache.put(token, userId);
    }

    public JwtAuthService getJwtAuthService() {
        return jwtAuthService;
    }
}