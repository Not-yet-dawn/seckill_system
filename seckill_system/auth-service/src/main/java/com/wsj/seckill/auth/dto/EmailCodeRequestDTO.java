package com.wsj.seckill.auth.dto;

import lombok.Data;
import java.io.Serializable;

/**
 * 邮箱验证码请求DTO
 */
@Data
public class EmailCodeRequestDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    
    /**
     * 邮箱地址
     */
    private String email;
}
