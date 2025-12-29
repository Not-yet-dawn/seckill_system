package com.wsj.seckill.auth.service.impl;

import com.wsj.seckill.auth.service.JwtService;
import com.wsj.seckill.auth.dto.TokenValidationResultDTO;
import com.wsj.seckill.auth.config.JwtProperties;
import com.wsj.seckill.common.dto.ResultDTO;
import io.jsonwebtoken.*;
import io.jsonwebtoken.security.Keys;
import org.apache.dubbo.config.annotation.DubboService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * JWT 服务实现：签发和验证 HS512 Token，移除黑名单检查
 */
@Service
@RefreshScope
@DubboService
@Slf4j
public class JwtServiceImpl implements JwtService {
    
    private final JwtProperties jwtProperties;
    private final StringRedisTemplate stringRedisTemplate;
    
    public JwtServiceImpl(JwtProperties jwtProperties, StringRedisTemplate stringRedisTemplate) {
        this.jwtProperties = jwtProperties;
        this.stringRedisTemplate = stringRedisTemplate;
    }

    private SecretKey getSecretKey() {
        return Keys.hmacShaKeyFor(jwtProperties.getSecret().getBytes());
    }

    @Override
    public String generateToken(String userId) {
        return createToken(new HashMap<>(), userId, jwtProperties.getExpiration());
    }
    
    public String generateRefreshToken(String userId) {
        return createToken(new HashMap<>(), userId, jwtProperties.getRefreshExpiration());
    }
    
    @Override
    public String refreshToken(String refreshToken) {
        Claims claims = parseToken(refreshToken);
        if (claims == null) {
            throw new IllegalArgumentException("无效的刷新 Token");
        }
        String userId = claims.getSubject();
        return generateToken(userId);
    }

    @Override
    public String extractUserId(String token) {
        Claims claims = parseToken(token);
        return claims != null ? claims.getSubject() : null;
    }

    @Override
    public long getRemainingTtlSeconds(String token) {
        Claims claims = parseToken(token);
        if (claims == null) {
            return 0L;
        }
        Date expiration = claims.getExpiration();
        if (expiration == null) {
            return 0L;
        }
        long remainingMillis = expiration.getTime() - System.currentTimeMillis();
        return remainingMillis > 0 ? remainingMillis / 1000 : 0L;
    }

    @Override
    public boolean validateTokenInternal(String token) {
        return parseToken(token) != null;
    }

    @Override
    public ResultDTO<TokenValidationResultDTO> validateToken(String accessToken) {
        Claims claims = parseToken(accessToken);
        if (claims == null) {
            return ResultDTO.<TokenValidationResultDTO>builder()
                    .code(401)
                    .msg("Token 无效或已过期")
                    .build();
        }

        String userId = claims.getSubject();

        TokenValidationResultDTO result = new TokenValidationResultDTO(userId);
        return ResultDTO.<TokenValidationResultDTO>builder()
                .code(200)
                .msg("success")
                .data(result)
                .build();
    }
    
    @Override
    public void addToBlacklist(String token, long ttl) {
        if (token != null && ttl > 0) {
            stringRedisTemplate.opsForValue().set("jwt:blacklist:" + token, "revoked", ttl, TimeUnit.SECONDS);
        }
    }
    
    @Override
    public void invalidateUserTokens(String userId, String currentToken) {
        // 压测期间减少 Redis 操作，提升登录吞吐量
        // 为用户生成一个唯一的键，用于标识该用户的所有token
        // String userTokenKey = "user_tokens:" + userId;
        
        // 将当前token添加到用户的token集合中
        // if (currentToken != null) {
        //     stringRedisTemplate.opsForSet().add(userTokenKey, currentToken);
        //     // 设置过期时间，与token的过期时间一致
        //     stringRedisTemplate.expire(userTokenKey, jwtProperties.getExpiration(), TimeUnit.MILLISECONDS);
        // }
    }
    
    private String createToken(Map<String, Object> claims, String subject, long expiration) {
        Date now = new Date();
        Date tokenExpirationDate = new Date(now.getTime() + expiration);
        return Jwts.builder()
                .claims(claims)
                .subject(subject)
                .issuedAt(now)
                .expiration(tokenExpirationDate)
                .signWith(getSecretKey(), Jwts.SIG.HS512)
                .compact();
    }

    private Claims parseToken(String token) {
        try {
            return Jwts.parser()
                    .verifyWith(getSecretKey())
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
        } catch (ExpiredJwtException e) {
            log.warn("JWT token expired: {}", e.getMessage());
            return null;
        } catch (MalformedJwtException e) {
            log.warn("JWT token malformed: {}", e.getMessage());
            return null;
        } catch (io.jsonwebtoken.security.SignatureException e) {
            log.warn("JWT signature validation failed: {}", e.getMessage());
            return null;
        } catch (Exception e) {
            log.error("JWT token parsing error: {}", e.getMessage(), e);
            return null;
        }
    }
}