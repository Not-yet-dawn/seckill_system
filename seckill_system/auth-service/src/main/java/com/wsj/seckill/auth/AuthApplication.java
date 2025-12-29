package com.wsj.seckill.auth;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.ComponentScan;

/**
 * 认证服务启动类
 */
@SpringBootApplication()
@EnableDiscoveryClient  // 启用Nacos服务发现
@MapperScan("com.wsj.seckill.auth.mapper") // 扫描Mapper接口
@EnableDubbo(scanBasePackages = "com.wsj.seckill.auth.service.impl") // 启用Dubbo并指定服务扫描包
@EnableScheduling // 启用定时任务
@EnableAsync // 启用异步任务
@ComponentScan(basePackages = {"com.wsj.seckill.auth", "com.wsj.seckill.common"}) // 扫描公共模块
public class AuthApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(AuthApplication.class, args);
    }
}