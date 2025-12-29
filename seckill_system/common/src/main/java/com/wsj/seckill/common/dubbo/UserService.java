package com.wsj.seckill.common.dubbo;

import com.wsj.seckill.common.dto.UserDTO;

/**
 * 用户服务Dubbo接口
 */
public interface UserService {
    
    /**
     * 根据用户ID获取用户信息
     * @param userId 用户ID
     * @return 用户信息DTO
     */
    UserDTO getUserById(Long userId);
    
    /**
     * 根据用户名获取用户信息
     * @param username 用户名
     * @return 用户信息DTO
     */
    UserDTO getUserByUsername(String username);
}