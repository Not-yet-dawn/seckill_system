package com.wsj.seckill.payment;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Spring Boot 启动类：初始化支付服务
 */
@SpringBootApplication
@EnableDubbo
@EnableDiscoveryClient  // 启用服务发现
@MapperScan("com.wsj.seckill.payment.mapper") // 扫描Mapper接口
@EnableScheduling // 启用定时任务
@EnableAsync // 启用异步任务
@EnableCaching // 启用缓存
public class PaymentApplication {
    public static void main(String[] args) {
        SpringApplication.run(PaymentApplication.class, args);
    }
}