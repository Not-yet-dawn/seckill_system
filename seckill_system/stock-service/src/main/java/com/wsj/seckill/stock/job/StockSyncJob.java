package com.wsj.seckill.stock.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.wsj.seckill.common.util.RedisKeyUtil;
import com.wsj.seckill.stock.entity.SeckillActivity;
import com.wsj.seckill.stock.mapper.SeckillActivityMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 库存同步任务：定时将数据库中的库存同步到 Redis 中
 * 确保秒杀开始前 Redis 中有正确的库存数据
 */
@Component
@Slf4j
public class StockSyncJob {

    @Autowired
    private SeckillActivityMapper seckillActivityMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 定时同步库存到 Redis
     * 建议频率：30 秒执行一次，确保 Redis 与数据库最终一致性
     */
    @Scheduled(fixedDelay = 30000)
    public void syncStockToRedis() {
        log.info("开始执行库存同步任务...");
        try {
            // 1. 查询进行中或即将开始的秒杀活动 (status=1 为进行中, status=0 为未开始)
            LambdaQueryWrapper<SeckillActivity> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.in(SeckillActivity::getStatus, 0, 1)
                        .gt(SeckillActivity::getEndTime, LocalDateTime.now());
            
            List<SeckillActivity> activities = seckillActivityMapper.selectList(queryWrapper);
            if (activities == null || activities.isEmpty()) {
                log.info("当前没有需要同步库存的活跃秒杀活动");
                return;
            }

            for (SeckillActivity activity : activities) {
                syncSingleSkuStock(activity.getSkuId(), activity.getTotalStock());
            }
            
            log.info("库存同步任务执行完成，共处理 {} 个活动", activities.size());
        } catch (Exception e) {
            log.error("库存同步任务执行异常", e);
        }
    }

    /**
     * 同步单个 SKU 的库存到 Redis
     * @param skuId SKU ID
     * @param totalStock 活动库存
     */
    private void syncSingleSkuStock(Long skuId, Integer totalStock) {
        String stockKey = RedisKeyUtil.getSkuStockKey(String.valueOf(skuId));
        
        // 只有在 Redis 中不存在库存时才从数据库同步（预热逻辑）
        Boolean hasKey = stringRedisTemplate.hasKey(stockKey);
        
        if (Boolean.FALSE.equals(hasKey)) {
            String dbStockStr = String.valueOf(totalStock);
            stringRedisTemplate.opsForValue().set(stockKey, dbStockStr, 1, TimeUnit.DAYS);
            log.info("预热 SKU {} 活动库存到 Redis: {}", skuId, dbStockStr);
        } else {
            if (log.isDebugEnabled()) {
                log.debug("SKU {} 库存已在 Redis 中，跳过同步", skuId);
            }
        }
    }
}
