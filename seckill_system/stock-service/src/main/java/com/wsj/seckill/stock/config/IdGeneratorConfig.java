package com.wsj.seckill.stock.config;

import com.wsj.seckill.common.util.SnowflakeIdUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.net.InetAddress;
import java.net.UnknownHostException;

@Configuration
public class IdGeneratorConfig {

    private static final Logger log = LoggerFactory.getLogger(IdGeneratorConfig.class);

    @Value("${snowflake.machineId:-1}")
    private long machineId;

    @Bean("stockSnowflakeIdUtil")
    public SnowflakeIdUtil stockSnowflakeIdUtil() {
        if (machineId == -1) {
            try {
                // 获取主机名，Docker 容器的主机名通常是唯一的容器 ID
                String hostName = InetAddress.getLocalHost().getHostName();
                // 使用主机名的哈希值作为机器 ID (SnowflakeIdUtil 中 MACHINE_BIT 为 10，最大值为 1023)
                machineId = Math.abs(hostName.hashCode()) % 1024;
                log.info("Snowflake machineId not configured, generated from hostname [{}]: {}", hostName, machineId);
            } catch (UnknownHostException e) {
                machineId = System.currentTimeMillis() % 1024;
                log.warn("Failed to get hostname, using timestamp as machineId: {}", machineId);
            }
        } else {
            log.info("Using configured Snowflake machineId: {}", machineId);
        }
        return new SnowflakeIdUtil(machineId);
    }
}
