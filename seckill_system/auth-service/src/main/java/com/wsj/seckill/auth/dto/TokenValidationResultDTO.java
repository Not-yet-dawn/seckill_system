package com.wsj.seckill.auth.dto;

import lombok.Data;
import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

/**
 * 令牌验证结果DTO
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TokenValidationResultDTO {
    
    /**
     * 验证是否成功
     */
    private boolean valid;
    
    /**
     * 用户ID
     */
    private String userId;
    
    /**
     * 用户名
     */
    private String username;
    
    /**
     * 错误信息
     */
    private String errorMessage;
    
    /**
     * 构造函数
     * @param userId 用户ID
     */
    public TokenValidationResultDTO(String userId) {
        this.valid = true;
        this.userId = userId;
        this.username = null;
        this.errorMessage = null;
    }
}
