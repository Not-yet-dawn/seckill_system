package com.wsj.seckill.auth.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 注册请求DTO
 */
@Data
public class RegisterRequestDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    
    /**
     * 用户名
     */
    private String username;
    
    /**
     * 密码
     */
    private String password;
    
    /**
     * 邮箱
     */
    private String email;
    
    /**
     * 验证码
     */
    private String code;
    
    /**
     * 获取邮箱验证码
     * @return 邮箱验证码
     */
    public String getEmailCode() {
        return code;
    }
}
