package com.wsj.seckill.auth.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.wsj.seckill.auth.mapper.UserMapper;
import com.wsj.seckill.common.dubbo.UserService;
import com.wsj.seckill.common.dto.UserDTO;
import com.wsj.seckill.auth.entity.User;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;

/**
 * Dubbo用户服务实现类
 */
@DubboService(interfaceClass = com.wsj.seckill.common.dubbo.UserService.class)
@Service
public class DubboUserServiceImpl implements UserService {

    private final UserMapper userMapper;
    
    public DubboUserServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public UserDTO getUserById(Long userId) {
        if (userId == null) {
            return null;
        }
        
        User user = userMapper.selectById(userId);
        if (user == null) {
            return null;
        }
        
        return convertToDTO(user);
    }

    @Override
    public UserDTO getUserByUsername(String username) {
        if (username == null || username.trim().isEmpty()) {
            return null;
        }
        
        QueryWrapper<User> queryWrapper = new QueryWrapper<>();
        queryWrapper.eq("username", username);
        queryWrapper.eq("deleted", 0);
        
        User user = userMapper.selectOne(queryWrapper);
        if (user == null) {
            return null;
        }
        
        return convertToDTO(user);
    }
    
    /**
     * 将User实体转换为UserDTO
     * @param user 用户实体
     * @return 用户DTO
     */
    private UserDTO convertToDTO(User user) {
        if (user == null) {
            return null;
        }
        
        UserDTO userDTO = new UserDTO();
        BeanUtils.copyProperties(user, userDTO);
        return userDTO;
    }
}