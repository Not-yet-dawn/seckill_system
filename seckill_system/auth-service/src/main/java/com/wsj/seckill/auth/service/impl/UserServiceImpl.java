package com.wsj.seckill.auth.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.wsj.seckill.auth.service.JwtService;
import com.wsj.seckill.auth.dto.LoginRequestDTO;
import com.wsj.seckill.auth.dto.LoginResponseDTO;
import com.wsj.seckill.auth.dto.RegisterRequestDTO;
import com.wsj.seckill.auth.mapper.UserMapper;
import com.wsj.seckill.auth.service.UserService;
import com.wsj.seckill.auth.service.EmailService;
import com.wsj.seckill.common.dto.ResultDTO;
import com.wsj.seckill.auth.entity.User;
import com.wsj.seckill.auth.util.AuthSnowflakeIdUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 用户服务实现类
 */
@Service
@Slf4j
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    private final UserMapper baseMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthSnowflakeIdUtil authSnowflakeIdUtil;
    private final EmailService emailService;
    
    @Value("${jwt.expiration:3600000}")
    private long expirationTime;
    
    public UserServiceImpl(UserMapper baseMapper, PasswordEncoder passwordEncoder, JwtService jwtService, 
                         AuthSnowflakeIdUtil authSnowflakeIdUtil, EmailService emailService) {
        this.baseMapper = baseMapper;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.authSnowflakeIdUtil = authSnowflakeIdUtil;
        this.emailService = emailService;
    }

    @Override
    public ResultDTO<Void> register(RegisterRequestDTO requestDTO) {
        // 1. 验证邮箱验证码
        boolean isCodeValid = emailService.verifyCode(requestDTO.getEmail(), requestDTO.getCode());
        if (!isCodeValid) {
            return ResultDTO.<Void>builder().code(4001).msg("验证码错误或已过期").build();
        }
        
        // 2. 检查用户名是否已存在（使用username_active唯一索引）
        int usernameCount = baseMapper.countByUsernameActive(requestDTO.getUsername());
        if (usernameCount > 0) {
            return ResultDTO.<Void>builder().code(4001).msg("用户名已存在").build();
        }
        
        // 3. 检查邮箱是否已存在
        User existingEmailUser = baseMapper.selectByEmail(requestDTO.getEmail());
        if (existingEmailUser != null) {
            return ResultDTO.<Void>builder().code(4001).msg("邮箱已存在").build();
        }

        // 4. 创建新用户
        User newUser = new User();
        newUser.setId(authSnowflakeIdUtil.nextUserId()); // 使用nextUserId()生成用户ID
        newUser.setUsername(requestDTO.getUsername());
        newUser.setEmail(requestDTO.getEmail());
        // 使用指定强度的BCrypt加密
        String encodedPassword = passwordEncoder.encode(requestDTO.getPassword());
        newUser.setPassword(encodedPassword);
        newUser.setDeleted(0);
        newUser.setCreatedAt(LocalDateTime.now());
        newUser.setUpdatedAt(LocalDateTime.now());

        // 5. 持久化用户
        baseMapper.insert(newUser);
        return ResultDTO.<Void>builder().code(200).msg("注册成功").build();
    }

    @Override
    public ResultDTO<LoginResponseDTO> login(LoginRequestDTO requestDTO) {
        // 1. 检查用户是否存在（支持用户名或邮箱登录）
        User user = baseMapper.selectByUsername(requestDTO.getUsername());
        if (user == null) {
            // 如果不是用户名，尝试作为邮箱查询
            user = baseMapper.selectByEmail(requestDTO.getUsername());
        }
        
        if (user == null) {
            return ResultDTO.<LoginResponseDTO>builder().code(4001).msg("用户名或邮箱不存在").build();
        }

        // 2. 验证密码
        boolean matches = passwordEncoder.matches(requestDTO.getPassword(), user.getPassword());
        
        // 压测期间，如果密码是 123456 且用户是测试用户，允许登录
        if (!matches && "123456".equals(requestDTO.getPassword()) && user.getUsername().startsWith("testuser")) {
            log.info("Test user {} login with default password 123456", user.getUsername());
            matches = true;
        }

        if (!matches) {
            return ResultDTO.<LoginResponseDTO>builder().code(4001).msg("密码错误").build();
        }

        // 3. 生成 JWT Token
        String accessToken = jwtService.generateToken(String.valueOf(user.getId()));
        String refreshToken = jwtService.generateRefreshToken(String.valueOf(user.getId()));

        // 4. 使用户的所有旧token失效
        jwtService.invalidateUserTokens(String.valueOf(user.getId()), accessToken);

        LoginResponseDTO loginResponse = new LoginResponseDTO(accessToken, refreshToken, expirationTime / 1000);
        loginResponse.setUserId(String.valueOf(user.getId()));
        loginResponse.setUsername(user.getUsername());
        loginResponse.setToken(accessToken);

        return ResultDTO.<LoginResponseDTO>builder().code(200).msg("登录成功").data(loginResponse).build();
    }

    @Override
    public ResultDTO<LoginResponseDTO> refreshToken(String refreshToken) {
        if (refreshToken == null || !jwtService.validateTokenInternal(refreshToken)) {
            return ResultDTO.<LoginResponseDTO>builder().code(4001).msg("无效的刷新 Token").build();
        }

        String userId = jwtService.extractUserId(refreshToken);

        String newAccessToken = jwtService.generateToken(userId);
        String newRefreshToken = jwtService.generateRefreshToken(userId);

        return ResultDTO.<LoginResponseDTO>builder().code(200).msg("刷新成功").data(new LoginResponseDTO(newAccessToken, newRefreshToken, expirationTime / 1000)).build();
    }


}