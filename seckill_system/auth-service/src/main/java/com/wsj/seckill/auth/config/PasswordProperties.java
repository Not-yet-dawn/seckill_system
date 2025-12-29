package com.wsj.seckill.auth.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 密码强度配置类
 */
@Component
@ConfigurationProperties(prefix = "auth.password")
@Data
public class PasswordProperties {
    
    private int strength = 12; // 默认强度12

    public int getStrength() {
        return strength;
    }

    public void setStrength(int strength) {
        this.strength = strength;
    }
}