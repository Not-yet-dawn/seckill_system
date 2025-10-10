package com.example.miaosha.service;

import com.example.miaosha.entity.User;
import com.example.miaosha.dto.LoginDTO;
import com.example.miaosha.dto.RegisterDTO;

public interface UserService {
    
    /**
     * 用户登录
     */
    User login(LoginDTO loginDTO);
    
    /**
     * 用户注册
     */
    User register(RegisterDTO registerDTO);
    
    /**
     * 根据用户名查询用户
     */
    User findByUsername(String username);
    
    /**
     * 根据手机号查询用户
     */
    User findByPhone(String phone);
}