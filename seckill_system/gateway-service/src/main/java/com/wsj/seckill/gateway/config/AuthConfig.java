package com.wsj.seckill.gateway.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * 认证配置类
 * 加载认证白名单配置
 */
@Configuration
@ConfigurationProperties(prefix = "auth")
public class AuthConfig {

    /**
     * 不需要认证的路径白名单
     */
    private List<String> whiteList;

    /**
     * 检查路径是否在白名单中
     * @param path 请求路径
     * @return 是否在白名单中
     */
    public boolean isWhiteList(String path) {
        if (whiteList == null || whiteList.isEmpty()) {
            return false;
        }
        return whiteList.stream().anyMatch(path::startsWith);
    }

    // getter and setter
    public List<String> getWhiteList() {
        return whiteList;
    }

    public void setWhiteList(List<String> whiteList) {
        this.whiteList = whiteList;
    }
}