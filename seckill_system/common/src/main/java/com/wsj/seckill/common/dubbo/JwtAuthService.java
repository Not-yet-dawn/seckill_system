package com.wsj.seckill.common.dubbo;

/**
 * JWT认证服务接口
 */
public interface JwtAuthService {
    
    /**
     * 验证JWT令牌并返回用户ID
     */
    String validateToken(String token);
}
