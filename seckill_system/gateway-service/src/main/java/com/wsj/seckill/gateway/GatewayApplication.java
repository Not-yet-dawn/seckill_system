package com.wsj.seckill.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

// 网关服务不直接访问数据库
@SpringBootApplication
@EnableDiscoveryClient
public class GatewayApplication {
    static {
        // 优化 Netty 线程数和连接池
        System.setProperty("reactor.netty.ioWorkerCount", String.valueOf(Runtime.getRuntime().availableProcessors() * 2));
        System.setProperty("reactor.netty.pool.maxConnections", "8000");
        System.setProperty("reactor.netty.pool.acquireTimeout", "10000");
    }

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}