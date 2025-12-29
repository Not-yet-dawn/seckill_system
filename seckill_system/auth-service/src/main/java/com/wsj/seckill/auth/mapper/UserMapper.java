package com.wsj.seckill.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wsj.seckill.auth.entity.User;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

/**
 * 用户 Mapper：操作 user 表，查询用户名
 */
@Mapper
public interface UserMapper extends BaseMapper<User> {
    
    /**
     * 根据用户名查询用户
     * @param username 用户名
     * @return 用户实体
     */
    @Select("SELECT id, username, password, email, phone, avatar_url, deleted, created_at, updated_at FROM user WHERE username = #{username} AND deleted = 0")
    User selectByUsername(String username);
    
    /**
     * 根据邮箱查询用户
     * @param email 邮箱
     * @return 用户实体
     */
    @Select("SELECT id, username, password, email, phone, avatar_url, deleted, created_at, updated_at FROM user WHERE email = #{email} AND deleted = 0")
    User selectByEmail(String email);
    
    /**
     * 检查用户名是否已存在（针对未删除用户）
     * @param username 用户名
     * @return 存在的记录数
     */
    @Select("SELECT COUNT(1) FROM user WHERE username = #{username} AND deleted = 0")
    int countByUsernameActive(String username);
}