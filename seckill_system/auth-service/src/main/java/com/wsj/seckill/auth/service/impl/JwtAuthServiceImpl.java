package com.wsj.seckill.auth.service.impl;

import com.wsj.seckill.auth.service.JwtService;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import com.wsj.seckill.common.dubbo.JwtAuthService;

/**
 * Dubbo 服务实现：校验 Token，返回 user_id，用于其他服务权限校验
 */
@DubboService(interfaceClass = com.wsj.seckill.common.dubbo.JwtAuthService.class)
@RefreshScope
public class JwtAuthServiceImpl implements JwtAuthService {
    
    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(JwtAuthServiceImpl.class);
    
    private final JwtService jwtService;

    public JwtAuthServiceImpl(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    public String validateToken(String token) {
        logger.info("Starting token validation for token: {}...", token.substring(0, Math.min(token.length(), 10)));
        try {
            // 检查令牌是否在黑名单中
            if (isTokenInBlacklist(token)) {
                logger.warn("Token is in blacklist");
                return null;
            }

            // 使用 jwtService 提取用户ID，它内部已经处理了验证
            String userId = jwtService.extractUserId(token);
            if (userId == null) {
                logger.warn("Failed to extract userId from token (token might be invalid or expired)");
                return null;
            }

            logger.info("Token validated successfully for user: {}", userId);
            return userId;
        } catch (Exception e) {
            logger.error("Unexpected error during token validation", e);
            throw e; // 抛出异常，让调用方知道是系统故障而不是 Token 无效
        }
    }

    /**
     * 检查令牌是否在黑名单中
     * @param token JWT令牌
     * @return 是否在黑名单中
     */
    private boolean isTokenInBlacklist(String token) {
        // 这里可以添加黑名单检查逻辑
        // 例如：return stringRedisTemplate.hasKey("jwt:blacklist:" + token);
        return false;
    }
}