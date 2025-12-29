package com.wsj.seckill.auth.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 用户实体类：对应数据库中的 user 表
 * 使用雪花算法生成ID，支持逻辑删除功能
 */
@Data
@TableName("user")
public class User {
    
    /**
     * 用户ID，使用雪花算法生成，由MyBatis Plus自动分配
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;
    
    /**
     * 用户名，用于登录和显示
     */
    @TableField("username")
    private String username;
    
    /**
     * 邮箱地址，用于接收验证码和通知
     */
    @TableField("email")
    private String email;
    
    /**
     * 手机号码，用于接收短信验证码
     */
    @TableField("phone")
    private String phone;
    
    /**
     * 密码，使用BCrypt算法加密存储
     */
    @TableField("password")
    private String password;
    
    /**
     * 用户头像URL，存储头像图片的链接地址
     */
    @TableField("avatar_url")
    private String avatarUrl;
    
    /**
     * 逻辑删除标记：0表示未删除，1表示已删除
     * 使用@TableLogic注解实现逻辑删除功能
     */
    @TableLogic
    private Integer deleted;
    
    /**
     * 用于实现唯一约束的生成列
     * 仅对未删除的用户保留唯一性约束
     * exist = false 表示该字段不在数据库中存在
     * select = false 表示查询时不包含该字段
     */
    @TableField(value = "username_active", exist = false, select = false)
    private String usernameActive;
    
    /**
     * 创建时间，在插入记录时自动填充
     */
    @TableField(value = "created_at", fill = FieldFill.INSERT)
    private LocalDateTime createdAt;
    
    /**
     * 更新时间，在插入和更新记录时自动填充
     */
    @TableField(value = "updated_at", fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updatedAt;
}