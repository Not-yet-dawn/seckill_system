package com.wsj.seckill.auth.filter;

import com.wsj.seckill.auth.service.JwtService;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * JWT 过滤器：@Component, 拦截请求, 校验 Token, 解析 Claims (user_id), 异常返回 401
 */
@Component
public class JwtFilter extends OncePerRequestFilter {
    
    private final JwtService jwtService;
    private final StringRedisTemplate stringRedisTemplate;
    
    public JwtFilter(JwtService jwtService, StringRedisTemplate stringRedisTemplate) {
        this.jwtService = jwtService;
        this.stringRedisTemplate = stringRedisTemplate;
    }
    
    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        
        String token = extractToken(request);
        
        if (token != null) {
            // 先检查 Redis 黑名单
            try {
                Boolean blacklisted = stringRedisTemplate.hasKey("jwt:blacklist:" + token);
                if (Boolean.TRUE.equals(blacklisted)) {
                    response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                    response.getWriter().write("Unauthorized: Token Revoked");
                    return;
                }
                
                // 检查用户token集合
                String userId = jwtService.extractUserId(token);
                if (userId != null) {
                    String userTokenKey = "user_tokens:" + userId;
                    Boolean isUserToken = stringRedisTemplate.opsForSet().isMember(userTokenKey, token);
                    if (Boolean.FALSE.equals(isUserToken)) {
                        // 如果token不在用户的token集合中，说明是旧token
                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                        response.getWriter().write("Unauthorized: Token Expired");
                        return;
                    }
                }
            } catch (Exception redisEx) {
                // Redis 不可用时忽略黑名单检查，继续执行 Token 校验
            }

            if (jwtService.validateTokenInternal(token)) {
                String userId = jwtService.extractUserId(token);

                if (userId != null) {
                    UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                            userId, null, null
                    );
                    SecurityContextHolder.getContext().setAuthentication(authentication);
                }
            } else {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.getWriter().write("Unauthorized: Invalid Token");
                return;
            }
        }
        
        filterChain.doFilter(request, response);
    }
    
    private String extractToken(HttpServletRequest request) {
        String bearerToken = request.getHeader("Authorization");
        if (bearerToken != null && bearerToken.startsWith("Bearer ")) {
            return bearerToken.substring(7);
        }
        return null;
    }
}