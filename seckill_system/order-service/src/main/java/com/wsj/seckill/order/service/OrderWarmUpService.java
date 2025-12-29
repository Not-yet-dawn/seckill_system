package com.wsj.seckill.order.service;

import com.wsj.seckill.common.dto.SkuDTO;
import com.wsj.seckill.common.dubbo.SkuQueryService;
import com.github.benmanes.caffeine.cache.Cache;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.boot.CommandLineRunner;

import java.util.List;

/**
 * Order Service 预热服务：启动时预热本地 Caffeine 缓存
 */
@Slf4j
@Service
public class OrderWarmUpService implements CommandLineRunner {

    @DubboReference(check = false, timeout = 2000, retries = 0, loadbalance = "shortestresponse", connections = 20)
    private SkuQueryService skuQueryService;

    @Autowired
    @Qualifier("skuCache")
    private Cache<Long, SkuDTO> skuCache;

    @Override
    public void run(String... args) throws Exception {
        try {
            log.info("开始预热 Order Service 本地缓存...");
            
            // 获取所有活跃的秒杀 SKU
            List<SkuDTO> activeSkus = skuQueryService.listActiveSkus();
            
            if (activeSkus != null) {
                for (SkuDTO skuDTO : activeSkus) {
                    try {
                        if (skuDTO != null && skuDTO.getId() != null) {
                            skuCache.put(skuDTO.getId(), skuDTO);
                        }
                    } catch (Exception e) {
                        log.error("预热 SKU 失败", e);
                    }
                }
                log.info("Order Service 本地缓存预热完成，共预热 {} 个 SKU", activeSkus.size());
            }
        } catch (Exception e) {
            log.warn("预热本地缓存异常 (可能数据库尚未就绪)，将由首次请求触发加载: {}", e.getMessage());
        }
    }
}
