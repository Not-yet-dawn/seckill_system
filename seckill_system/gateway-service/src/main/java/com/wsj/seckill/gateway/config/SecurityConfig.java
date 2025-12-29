package com.wsj.seckill.gateway.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;

/**
 * 网关安全配置类
 * 配置Spring Cloud Gateway的安全策略，使用WebFlux安全框架
 */
@Configuration
@EnableWebFluxSecurity
@Slf4j
public class SecurityConfig {

    /**
     * 配置网关安全过滤器链
     * 定义网关级别的安全策略，包括CSRF保护和权限控制
     * @param http ServerHttpSecurity配置对象
     * @return SecurityWebFilterChain实例
     */
    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        log.info("Loading Gateway SecurityConfig...");
        http
            // 禁用CSRF保护，因为网关通常作为API网关，不需要CSRF保护
            .csrf(csrf -> csrf.disable())
            // 配置请求授权规则，允许所有请求通过（具体权限控制由下游服务处理）
            .authorizeExchange(exchanges -> exchanges
                .anyExchange().permitAll()
            );
        return http.build();
    }
}
