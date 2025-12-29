package com.wsj.seckill.auth.controller;

import com.alibaba.csp.sentinel.annotation.SentinelResource;
import com.wsj.seckill.auth.dto.RegisterRequestDTO;
import com.wsj.seckill.auth.dto.LoginRequestDTO;
import com.wsj.seckill.auth.dto.LoginResponseDTO;
import com.wsj.seckill.auth.dto.EmailCodeRequestDTO;
import com.wsj.seckill.auth.service.JwtService;
import com.wsj.seckill.auth.service.UserService;
import com.wsj.seckill.auth.service.EmailService;
import com.wsj.seckill.common.dto.ResultDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.ResponseEntity;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Cookie;
import java.util.Map;

/**
 * 认证控制器：用户注册、登录、登出、刷新 Token
 * 负责处理所有与用户认证相关的HTTP请求
 */
@RestController
@RequestMapping("/auth")
@Slf4j
public class AuthController {
    
    // JWT服务，用于生成和验证JWT令牌
    private final JwtService jwtService;
    
    // 用户服务，处理用户相关的业务逻辑
    private final UserService userService;
    
    // 邮件服务，用于发送验证码邮件
    private final EmailService emailService;
    
    // JWT令牌过期时间配置，从配置文件读取，默认1小时（3600000毫秒）
    @Value("${jwt.expiration:3600000}")
    private long expirationTime;

    /**
     * 构造函数，注入依赖的服务
     * @param jwtService JWT服务
     * @param userService 用户服务
     * @param emailService 邮件服务
     */
    public AuthController(JwtService jwtService, UserService userService, EmailService emailService) {
        this.jwtService = jwtService;
        this.userService = userService;
        this.emailService = emailService;
    }

    /**
     * 发送邮箱验证码
     * @param requestDTO 邮箱验证码请求参数
     * @return 发送结果
     */
    @PostMapping("/send-email-code")
    @SentinelResource(value = "auth_send_email_code")
    public ResultDTO<Void> sendEmailCode(@RequestBody EmailCodeRequestDTO requestDTO) {
        try {
            boolean result = emailService.sendVerificationCode(requestDTO.getEmail());
            if (result) {
                return ResultDTO.<Void>builder().code(200).msg("验证码已发送，请查收邮件").build();
            } else {
                return ResultDTO.<Void>builder().code(4001).msg("验证码发送失败，请稍后重试").build();
            }
        } catch (Exception e) {
            return ResultDTO.<Void>builder().code(500).msg("验证码发送失败: " + e.getMessage()).build();
        }
    }

    /**
     * 用户注册
     * @param requestDTO 注册请求参数
     * @return 注册结果
     */
    @PostMapping("/register")
    @SentinelResource(value = "auth_register")
    public ResultDTO<Void> register(@RequestBody RegisterRequestDTO requestDTO) {
        try {
            return userService.register(requestDTO);
        } catch (IllegalArgumentException e) {
            return ResultDTO.<Void>builder().code(4001).msg(e.getMessage()).build();
        } catch (Exception e) {
            return ResultDTO.<Void>builder().code(500).msg("注册失败: " + e.getMessage()).build();
        }
    }

    /**
     * 用户登录
     * @param loginRequest 登录请求参数
     * @param response HTTP响应对象，用于设置Cookie
     * @return JWT Token 和 Refresh Token
     */
    @PostMapping("/login")
    @SentinelResource(value = "auth_login")
    public ResponseEntity<ResultDTO<LoginResponseDTO>> login(@RequestBody LoginRequestDTO loginRequest, HttpServletResponse response) {
        log.info("Login request received for user: {}", (loginRequest != null ? loginRequest.getUsername() : "null"));
        try {
            ResultDTO<LoginResponseDTO> result = userService.login(loginRequest);
            log.info("Login result for user {}: code={}, msg={}", (loginRequest != null ? loginRequest.getUsername() : "null"), result.getCode(), result.getMsg());
            if (result.getCode() != 200) {
                return ResponseEntity.status(result.getCode() == 429 ? 429 : (result.getCode() >= 400 && result.getCode() < 600 ? result.getCode() : 500))
                        .body(result);
            }
            
            LoginResponseDTO loginResponse = result.getData();
            if (loginResponse == null) {
                return ResponseEntity.status(500)
                        .body(ResultDTO.<LoginResponseDTO>builder().code(500).msg("登录失败：未获取到登录信息").build());
            }
            
            // 将Refresh Token通过Set-Cookie注入HTTP-Only Cookie
            if (loginResponse.getRefreshToken() != null) {
                Cookie refreshCookie = new Cookie("refresh_token", loginResponse.getRefreshToken());
                refreshCookie.setHttpOnly(true);
                refreshCookie.setSecure(false); // 在生产环境中应设置为true，并使用HTTPS
                refreshCookie.setPath("/");
                refreshCookie.setMaxAge(7 * 24 * 60 * 60); // 7天
                response.addCookie(refreshCookie);
            }
            
            // 在响应体中只返回Access Token和其他信息
            LoginResponseDTO responseDTO = new LoginResponseDTO(
                loginResponse.getAccessToken(), 
                null, 
                loginResponse.getExpiresIn()
            );
            responseDTO.setToken(loginResponse.getAccessToken());
            responseDTO.setUsername(loginRequest.getUsername());
            if (loginResponse.getUserId() != null) {
                responseDTO.setUserId(loginResponse.getUserId());
            }
            if (loginResponse.getUsername() != null) {
                responseDTO.setUsername(loginResponse.getUsername());
            }
            
            return ResponseEntity.ok(ResultDTO.<LoginResponseDTO>builder().code(200).msg("登录成功").data(responseDTO).build());
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(400)
                    .body(ResultDTO.<LoginResponseDTO>builder().code(4001).msg(e.getMessage()).build());
        } catch (Exception e) {
            return ResponseEntity.status(500)
                    .body(ResultDTO.<LoginResponseDTO>builder().code(500).msg("登录失败: " + e.getMessage()).build());
        }
    }
    
    /**
     * 用户登出
     * @param token JWT Token
     * @return 登出结果
     */
    @PostMapping("/logout")
    @SentinelResource(value = "auth_logout")
    public ResultDTO<String> logout(@RequestHeader("Authorization") String token) {
        try {
            if (token != null && token.startsWith("Bearer ")) {
                token = token.substring(7);
                long ttl = jwtService.getRemainingTtlSeconds(token);
                jwtService.addToBlacklist(token, ttl);
            }
            
            return ResultDTO.<String>builder().code(200).msg("登出成功").build();
        } catch (Exception e) {
            return ResultDTO.<String>builder().code(500).msg("登出失败: " + e.getMessage()).build();
        }
    }
    
    /**
     * 刷新 Token
     * @param refreshRequest 刷新请求参数
     * @param response HTTP响应对象，用于设置Cookie
     * @return 新的 JWT Token
     */
    @PostMapping("/refresh")
    @SentinelResource(value = "auth_refresh")
    public ResultDTO<LoginResponseDTO> refresh(@RequestBody(required = false) Map<String, String> refreshRequest, 
                                             @CookieValue(value = "refresh_token", required = false) String refreshTokenCookie,
                                             HttpServletResponse response) {
        try {
            // 优先从Cookie中获取refresh token，其次从请求体中获取
            String oldRefreshToken = refreshTokenCookie;
            if (oldRefreshToken == null && refreshRequest != null) {
                oldRefreshToken = refreshRequest.get("refreshToken");
            }
            
            if (oldRefreshToken == null || !jwtService.validateTokenInternal(oldRefreshToken)) {
                return ResultDTO.<LoginResponseDTO>builder().code(4001).msg("无效的刷新 Token").build();
            }

            String userId = String.valueOf(jwtService.extractUserId(oldRefreshToken));

            String newAccessToken = jwtService.generateToken(userId);
            String newRefreshToken = jwtService.generateRefreshToken(userId);
            
            // 将新的Refresh Token通过Set-Cookie注入HTTP-Only Cookie
            Cookie refreshCookie = new Cookie("refresh_token", newRefreshToken);
            refreshCookie.setHttpOnly(true);
            refreshCookie.setSecure(false); // 在生产环境中应设置为true，并使用HTTPS
            refreshCookie.setPath("/");
            refreshCookie.setMaxAge(7 * 24 * 60 * 60); // 7天
            response.addCookie(refreshCookie);

            // 在响应体中只返回Access Token
            LoginResponseDTO responseDTO = new LoginResponseDTO(newAccessToken, null, expirationTime / 1000);
            return ResultDTO.<LoginResponseDTO>builder().code(200).msg("刷新成功").data(responseDTO).build();
        } catch (Exception e) {
            return ResultDTO.<LoginResponseDTO>builder().code(500).msg("刷新失败: " + e.getMessage()).build();
        }
    }
}