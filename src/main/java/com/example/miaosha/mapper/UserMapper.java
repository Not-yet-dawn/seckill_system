package com.example.miaosha.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.miaosha.entity.User;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface UserMapper extends BaseMapper<User> {
    
    /**
     * 根据用户名查询用户
     */
    User selectByUsername(String username);
    
    /**
     * 根据手机号查询用户
     */
    User selectByPhone(String phone);
}