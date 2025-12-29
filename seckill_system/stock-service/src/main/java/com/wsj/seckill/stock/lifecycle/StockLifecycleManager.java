package com.wsj.seckill.stock.lifecycle;

import com.wsj.seckill.stock.entity.Stock;
import com.wsj.seckill.common.util.RedisKeyUtil;
import com.wsj.seckill.stock.mapper.StockMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * 库存生命周期管理器：处理库存的初始化、更新和清理
 */
@Service
@Slf4j
public class StockLifecycleManager {

    @Autowired
    private StockMapper stockMapper;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 初始化库存
     * @param skuId SKU ID
     * @param initialStock 初始库存
     */
    public void initializeStock(String skuId, int initialStock) {
        try {
            // 创建库存记录
            Stock stock = new Stock();
            stock.setSkuId(Long.valueOf(skuId));
            stock.setTotal(initialStock);
            stock.setAvailable(initialStock);
            stock.setFrozen(0);
            stock.setVersion(0);
            
            // 插入数据库
            stockMapper.insert(stock);
            
            // 更新Redis缓存
            String stockKey = RedisKeyUtil.getSkuStockKey(skuId);
            stringRedisTemplate.opsForValue().set(stockKey, String.valueOf(initialStock));
            
            log.info("初始化库存成功，SKU: {}, 库存: {}", skuId, initialStock);
        } catch (Exception e) {
            log.error("初始化库存时发生异常，SKU: {}", skuId, e);
            throw new RuntimeException("初始化库存失败", e);
        }
    }

    /**
     * 更新库存
     * @param skuId SKU ID
     * @param newStock 新库存数量
     */
    public void updateStock(String skuId, int newStock) {
        try {
            // 更新数据库
            Stock stock = stockMapper.selectById(skuId);
            if (stock != null) {
                stock.setTotal(newStock);
                stock.setAvailable(newStock - stock.getFrozen()); // 保持冻结库存不变
                stockMapper.updateById(stock);
                
                // 更新Redis缓存
                String stockKey = RedisKeyUtil.getSkuStockKey(skuId);
                stringRedisTemplate.opsForValue().set(stockKey, String.valueOf(stock.getAvailable()));
                
                log.info("更新库存成功，SKU: {}, 新库存: {}", skuId, newStock);
            } else {
                log.warn("更新库存失败，SKU不存在: {}", skuId);
            }
        } catch (Exception e) {
            log.error("更新库存时发生异常，SKU: {}", skuId, e);
            throw new RuntimeException("更新库存失败", e);
        }
    }

    /**
     * 清理库存
     * @param skuId SKU ID
     */
    public void cleanupStock(String skuId) {
        try {
            // 从数据库删除
            stockMapper.deleteById(skuId);
            
            // 从Redis删除
            String stockKey = RedisKeyUtil.getSkuStockKey(skuId);
            stringRedisTemplate.delete(stockKey);
            
            log.info("清理库存成功，SKU: {}", skuId);
        } catch (Exception e) {
            log.error("清理库存时发生异常，SKU: {}", skuId, e);
            throw new RuntimeException("清理库存失败", e);
        }
    }
}