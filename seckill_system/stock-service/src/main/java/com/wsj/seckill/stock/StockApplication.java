package com.wsj.seckill.stock;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 库存服务启动类：@SpringBootApplication, @MapperScan("com.wsj.seckill.stock.mapper"),
 * @EnableDubbo(scanBasePackages = "com.wsj.seckill.stock.service.dubbo")
 */
@SpringBootApplication
@EnableDiscoveryClient  // 启用Nacos服务发现
@MapperScan("com.wsj.seckill.stock.mapper") // 扫描Mapper接口
@EnableDubbo(scanBasePackages = "com.wsj.seckill.stock.dubbo") // 启用Dubbo并指定服务扫描包
@EnableScheduling // 启用定时任务
@EnableAsync // 启用异步任务
@EnableCaching // 启用缓存
// @EnableRocketMQ // 启用RocketMQ (RocketMQ Spring Boot Starter will auto-scan listeners, but some versions need this)
@ComponentScan(basePackages = {"com.wsj.seckill.stock", "com.wsj.seckill.common"}) // 扫描公共模块
public class StockApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(StockApplication.class, args);
    }
}