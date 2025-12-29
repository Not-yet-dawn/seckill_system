package com.wsj.seckill.auth.service;

import com.wsj.seckill.auth.dto.TokenValidationResultDTO;
import com.wsj.seckill.common.dto.ResultDTO;

/**
 * JWT服务接口
 * 定义JWT令牌的生成、验证、刷新等操作
 */
public interface JwtService {
    
    /**
     * 生成JWT访问令牌
     * @param userId 用户ID
     * @return 生成的JWT令牌字符串
     */
    String generateToken(String userId);
    
    /**
     * 生成刷新令牌
     * 刷新令牌具有较长的有效期，用于获取新的访问令牌
     * @param userId 用户ID
     * @return 生成的刷新令牌字符串
     */
    String generateRefreshToken(String userId);
    
    /**
     * 刷新JWT令牌
     * 使用旧的令牌生成新的令牌
     * @param token 旧的JWT令牌
     * @return 新的JWT令牌
     */
    String refreshToken(String token);
    
    /**
     * 从JWT令牌中提取用户ID
     * @param token JWT令牌
     * @return 用户ID字符串
     */
    String extractUserId(String token);
    
    /**
     * 获取令牌剩余有效期（秒）
     * @param token JWT令牌
     * @return 剩余有效时间（秒）
     */
    long getRemainingTtlSeconds(String token);
    
    /**
     * 内部验证令牌
     * 仅验证令牌的签名和有效期，不检查黑名单
     * @param token JWT令牌
     * @return 验证结果，true表示有效
     */
    boolean validateTokenInternal(String token);
    
    /**
     * 验证JWT令牌
     * 完整的令牌验证，包括签名、有效期和黑名单检查
     * @param token JWT令牌
     * @return 验证结果DTO，包含详细验证信息
     */
    ResultDTO<TokenValidationResultDTO> validateToken(String token);
    
    /**
     * 将令牌添加到黑名单
     * 用于登出操作，使令牌失效
     * @param token 要加入黑名单的令牌
     * @param ttl 令牌在黑名单中的存活时间（秒）
     */
    void addToBlacklist(String token, long ttl);
    
    /**
     * 使用户的所有令牌失效
     * 用于安全操作，如密码修改后使所有令牌失效
     * @param userId 用户ID
     * @param currentToken 当前有效的令牌（不加入黑名单）
     */
    void invalidateUserTokens(String userId, String currentToken);
}
