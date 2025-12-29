package com.wsj.seckill.stock.dubbo;

import com.wsj.seckill.common.dto.SkuDTO;
import com.wsj.seckill.common.dubbo.SkuQueryService;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.annotation.PostConstruct;
import java.util.concurrent.TimeUnit;

/**
 * Dubbo 服务实现：@DubboService, 实现 SkuQueryService 接口, 提供 getSkuById (查询 SKU, 从 Redis 缓存),
 * checkSpuExists (验证 SPU 存在, 异步返回 CompletableFuture<Boolean>)
 */
@Slf4j
@DubboService(interfaceClass = com.wsj.seckill.common.dubbo.SkuQueryService.class)
@Service
public class SkuQueryServiceImpl implements SkuQueryService {
    
    @Autowired
    private com.wsj.seckill.stock.mapper.SkuMapper skuMapper;
    
    @Autowired
    private com.wsj.seckill.stock.mapper.SeckillActivityMapper seckillActivityMapper;

    @Autowired
    private com.wsj.seckill.stock.mapper.StockMapper stockMapper;

    @Autowired
    private com.wsj.seckill.stock.mapper.SpuMapper spuMapper;

    private Cache<Long, SkuDTO> skuCache;

    @PostConstruct
    public void init() {
        log.info("SkuQueryServiceImpl initialized and ready for Dubbo calls");
        skuCache = Caffeine.newBuilder()
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .maximumSize(5000)
                .build();
        
        // 预热逻辑：启动时加载活跃 SKU
        try {
            log.info("开始预热 SKU 本地缓存...");
            java.util.List<com.wsj.seckill.stock.entity.SeckillActivity> activities = seckillActivityMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.wsj.seckill.stock.entity.SeckillActivity>()
                    .eq(com.wsj.seckill.stock.entity.SeckillActivity::getStatus, 1)
            );
            for (com.wsj.seckill.stock.entity.SeckillActivity activity : activities) {
                getSkuById(activity.getSkuId());
            }
            log.info("SKU 本地缓存预热完成，加载数量: {}", activities.size());
        } catch (Exception e) {
            log.error("SKU 本地缓存预热异常", e);
        }
    }

    @Override
    public SkuDTO getSkuById(Long skuId) {
        // 0. 优先从本地缓存获取
        SkuDTO cached = skuCache.getIfPresent(skuId);
        if (cached != null) {
            return cached;
        }

        if (log.isDebugEnabled()) {
            log.debug("SkuQueryServiceImpl.getSkuById, skuId: {}", skuId);
        }
        // 1. 查询 SKU 基础信息
        com.wsj.seckill.stock.entity.Sku sku = skuMapper.selectById(skuId);
        if (sku == null) {
            log.warn("Sku not found, skuId: {}", skuId);
            return null;
        }

        // 2. 查询库存信息
        com.wsj.seckill.stock.entity.Stock stock = stockMapper.selectById(skuId);

        // 3. 构造 DTO
        SkuDTO skuDTO = new SkuDTO();
        skuDTO.setId(sku.getId());
        skuDTO.setSpuId(sku.getSpuId());
        skuDTO.setName(sku.getSkuName());
        skuDTO.setPrice(sku.getOriginPrice()); // 默认原价
        skuDTO.setStock(stock != null ? stock.getAvailable() : 0);
        skuDTO.setSpecJson(sku.getSpecJson());

        log.info("SKU base price: {}", sku.getOriginPrice());

        // 4. 查询关联的秒杀活动（如果有进行中的活动，则使用秒杀价）
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.wsj.seckill.stock.entity.SeckillActivity> queryWrapper = 
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        queryWrapper.eq(com.wsj.seckill.stock.entity.SeckillActivity::getSkuId, skuId)
                   .eq(com.wsj.seckill.stock.entity.SeckillActivity::getStatus, 1); // 进行中
        
        com.wsj.seckill.stock.entity.SeckillActivity activity = seckillActivityMapper.selectOne(queryWrapper);
        if (activity != null) {
            log.info("Found active seckill activity: {}, price: {}", activity.getId(), activity.getSeckillPrice());
            skuDTO.setPrice(activity.getSeckillPrice());
            skuDTO.setSeckillPrice(String.valueOf(activity.getSeckillPrice()));
            skuDTO.setActivityId(activity.getId());
            skuDTO.setStartTime(activity.getStartTime());
            skuDTO.setEndTime(activity.getEndTime());
            skuDTO.setActivityStatus(activity.getStatus());
        } else {
            log.warn("No active seckill activity found for skuId: {}", skuId);
        }

        // 5. 放入本地缓存
        skuCache.put(skuId, skuDTO);

        return skuDTO;
    }
    
    @Override
    public boolean checkSpuExists(Long spuId) {
        // 实际实现中会验证 SPU 是否存在
        return true; // 模拟返回存在
    }

    @Override
    public java.util.List<SkuDTO> listActiveSkus() {
        log.info("SkuQueryServiceImpl.listActiveSkus");
        // 1. 查询所有进行中的活动
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.wsj.seckill.stock.entity.SeckillActivity> queryWrapper = 
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        queryWrapper.eq(com.wsj.seckill.stock.entity.SeckillActivity::getStatus, 1);
        
        java.util.List<com.wsj.seckill.stock.entity.SeckillActivity> activities = seckillActivityMapper.selectList(queryWrapper);
        java.util.List<SkuDTO> result = new java.util.ArrayList<>();
        
        for (com.wsj.seckill.stock.entity.SeckillActivity activity : activities) {
            SkuDTO dto = getSkuById(activity.getSkuId());
            if (dto != null) {
                result.add(dto);
            }
        }
        return result;
    }

    @Override
    public com.wsj.seckill.common.dto.SpuDTO getSpuDetailById(Long spuId) {
        log.info("SkuQueryServiceImpl.getSpuDetailById, spuId: {}", spuId);
        com.wsj.seckill.stock.entity.Spu spu = spuMapper.selectById(spuId);
        if (spu == null) return null;

        com.wsj.seckill.common.dto.SpuDTO spuDTO = new com.wsj.seckill.common.dto.SpuDTO();
        spuDTO.setId(spu.getId());
        spuDTO.setName(spu.getName());
        spuDTO.setBrand(spu.getBrand());
        spuDTO.setDescription(spu.getDescription());
        spuDTO.setCoverImageUrl(spu.getCoverImageUrl());
        spuDTO.setCategoryId(spu.getCategoryId());

        // 查询 SPU 下的所有 SKU
        com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<com.wsj.seckill.stock.entity.Sku> queryWrapper = 
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<>();
        queryWrapper.eq(com.wsj.seckill.stock.entity.Sku::getSpuId, spuId);
        java.util.List<com.wsj.seckill.stock.entity.Sku> skus = skuMapper.selectList(queryWrapper);

        java.util.List<SkuDTO> skuDTOs = new java.util.ArrayList<>();
        for (com.wsj.seckill.stock.entity.Sku sku : skus) {
            SkuDTO skuDTO = getSkuById(sku.getId());
            if (skuDTO != null) {
                skuDTOs.add(skuDTO);
            }
        }
        spuDTO.setSkus(skuDTOs);
        return spuDTO;
    }

    @Override
    public java.util.List<com.wsj.seckill.common.dto.SpuDTO> listActiveSpus() {
        log.info("SkuQueryServiceImpl.listActiveSpus");
        // 获取所有活跃的 SKU
        java.util.List<SkuDTO> activeSkus = listActiveSkus();
        
        // 按 SPU ID 分组
        java.util.Map<Long, com.wsj.seckill.common.dto.SpuDTO> spuMap = new java.util.HashMap<>();
        for (SkuDTO sku : activeSkus) {
            if (!spuMap.containsKey(sku.getSpuId())) {
                com.wsj.seckill.common.dto.SpuDTO spuDTO = getSpuDetailById(sku.getSpuId());
                if (spuDTO != null) {
                    // 只保留当前正在参加活动的 SKU
                    java.util.List<SkuDTO> filteredSkus = new java.util.ArrayList<>();
                    for (SkuDTO s : spuDTO.getSkus()) {
                        if (s.getActivityId() != null) {
                            filteredSkus.add(s);
                        }
                    }
                    spuDTO.setSkus(filteredSkus);
                    spuMap.put(sku.getSpuId(), spuDTO);
                }
            }
        }
        return new java.util.ArrayList<>(spuMap.values());
    }
}