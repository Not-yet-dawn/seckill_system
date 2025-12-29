package com.wsj.seckill.order;

import org.apache.dubbo.config.spring.context.annotation.EnableDubbo;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 订单服务启动类：@SpringBootApplication, @MapperScan("com.wsj.seckill.order.mapper"),
 * @EnableDubbo(scanBasePackages = "com.wsj.seckill.order.service.dubbo")
 */
@SpringBootApplication
@EnableDiscoveryClient  // 启用Nacos服务发现
@MapperScan({"com.wsj.seckill.order.mapper"}) // 扫描Mapper接口
@EnableDubbo(scanBasePackages = "com.wsj.seckill.order.service") // 启用Dubbo并指定服务扫描包
@EnableScheduling // 启用定时任务
@EnableAsync // 启用异步任务
@EnableCaching // 启用缓存
public class OrderApplication {
    
    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}