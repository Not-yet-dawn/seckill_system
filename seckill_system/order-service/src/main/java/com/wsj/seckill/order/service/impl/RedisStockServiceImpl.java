package com.wsj.seckill.order.service.impl;

import com.wsj.seckill.common.util.RedisKeyUtil;
import com.wsj.seckill.order.service.RedisStockService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import org.springframework.util.FileCopyUtils;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

@Slf4j
@Service
public class RedisStockServiceImpl implements RedisStockService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Autowired
    private ResourceLoader resourceLoader;

    private RedisScript<Long> stockDeductionRedisScript;
    private RedisScript<Long> rollbackPreDeductionRedisScript;

    @PostConstruct
    public void init() throws IOException {
        this.stockDeductionRedisScript = RedisScript.of(loadScript("classpath:lua/stock-deduction.lua"), Long.class);
        this.rollbackPreDeductionRedisScript = RedisScript.of(loadScript("classpath:lua/rollback-pre-deduction.lua"), Long.class);
    }

    private String loadScript(String path) throws IOException {
        Resource resource = resourceLoader.getResource(path);
        try (InputStream inputStream = resource.getInputStream()) {
            byte[] bytes = FileCopyUtils.copyToByteArray(inputStream);
            return new String(bytes, StandardCharsets.UTF_8);
        }
    }

    @Override
    public Long preDeductStock(String userId, String skuId, String activityId, Integer quantity, String orderNo, String orderJson) {
        String stockKey = RedisKeyUtil.getSkuStockKey(skuId);
        String limitKey = RedisKeyUtil.getUserLimitKey(userId, activityId);
        String mappingKey = RedisKeyUtil.getUserOrderMappingKey(userId, skuId);
        
        // 优化：预先计算所有参数，减少字符串操作
        String quantityStr = String.valueOf(quantity);
        String limitTTLStr = "3600";
        String timestampStr = String.valueOf(System.currentTimeMillis());

        return stringRedisTemplate.execute(
            stockDeductionRedisScript,
            Arrays.asList(stockKey, limitKey, mappingKey),
            quantityStr,
            limitTTLStr,
            orderNo,
            orderJson,
            userId,
            timestampStr
        );
    }

    @Override
    public void rollbackPreDeduction(String userId, String skuId, String activityId, Integer quantity, String mappingKey) {
        log.info("执行Redis预扣库存回滚，用户ID: {}, SKU ID: {}, 数量: {}", userId, skuId, quantity);
        try {
            String stockKey = RedisKeyUtil.getSkuStockKey(skuId);
            String limitKey = RedisKeyUtil.getUserLimitKey(userId, activityId);
            
            // 如果没传 mappingKey，尝试生成一个
            if (mappingKey == null) {
                mappingKey = RedisKeyUtil.getUserOrderMappingKey(userId, skuId);
            }
            
            stringRedisTemplate.execute(
                rollbackPreDeductionRedisScript,
                Arrays.asList(stockKey, limitKey, mappingKey),
                String.valueOf(quantity)
            );
            log.info("Redis预扣库存回滚完成");
        } catch (Exception e) {
            log.error("Redis预扣库存回滚异常", e);
        }
    }
}
