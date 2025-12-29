package com.wsj.seckill.order.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.FileCopyUtils;

import java.nio.charset.StandardCharsets;

@Slf4j
@Component
public class LuaScriptWarmup implements CommandLineRunner {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private ResourceLoader resourceLoader;

    @Override
    public void run(String... args) {
        log.info("开始预热 Order Service Lua 脚本...");
        warmup("classpath:lua/stock-deduction.lua");
        warmup("classpath:lua/rollback-pre-deduction.lua");
        log.info("Order Service Lua 脚本预热完成");
    }

    private void warmup(String path) {
        try {
            Resource resource = resourceLoader.getResource(path);
            String scriptSource = new String(FileCopyUtils.copyToByteArray(resource.getInputStream()), StandardCharsets.UTF_8);
            stringRedisTemplate.execute((org.springframework.data.redis.connection.RedisConnection connection) -> {
                connection.scriptingCommands().scriptLoad(scriptSource.getBytes(StandardCharsets.UTF_8));
                return null;
            });
            log.info("成功加载并预热脚本: {}", path);
        } catch (Exception e) {
            log.warn("脚本预热失败: {}, 错误: {}", path, e.getMessage());
        }
    }
}
