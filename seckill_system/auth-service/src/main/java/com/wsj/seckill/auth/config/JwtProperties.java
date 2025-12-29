package com.wsj.seckill.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * JWT配置类
 * 用于配置JWT令牌的相关参数，通过@ConfigurationProperties注解从配置文件读取
 */
@Component
@ConfigurationProperties(prefix = "jwt")
@Data
public class JwtProperties {
    
    /**
     * JWT签名密钥，用于生成和验证令牌的签名
     * 默认值：seckill-system-secret-key-seckill-system-secret-key-seckill-system-secret-key-seckill-001
     */
    private String secret = "seckill-system-secret-key-seckill-system-secret-key-seckill-system-secret-key-seckill-001";
    
    /**
     * 访问令牌过期时间（毫秒），默认1小时（3600000毫秒）
     */
    private long expiration = 3600000;
    
    /**
     * 刷新令牌过期时间（毫秒），默认7天（604800000毫秒）
     */
    private long refreshExpiration = 604800000;
    
    /**
     * JWT令牌的签发者，用于标识令牌的来源
     */
    private String issuer = "seckill-system";

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getExpiration() {
        return expiration;
    }

    public void setExpiration(long expiration) {
        this.expiration = expiration;
    }

    public long getRefreshExpiration() {
        return refreshExpiration;
    }

    public void setRefreshExpiration(long refreshExpiration) {
        this.refreshExpiration = refreshExpiration;
    }

    public String getIssuer() {
        return issuer;
    }

    public void setIssuer(String issuer) {
        this.issuer = issuer;
    }
}