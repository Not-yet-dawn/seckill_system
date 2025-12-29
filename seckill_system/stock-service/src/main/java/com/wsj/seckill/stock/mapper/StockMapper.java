package com.wsj.seckill.stock.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wsj.seckill.stock.entity.Stock;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * 库存 Mapper：@Mapper, 继承 BaseMapper<Stock>, 自定义 updateStockWithOptimisticLock
 * (WHERE version = ? AND stock_count >= ?, 返回受影响行数)
 */
public interface StockMapper extends BaseMapper<Stock> {
    
    /**
     * 使用乐观锁更新可用库存
     * @param skuId SKU ID
     * @param version 版本号
     * @param stockCount 扣减数量
     * @return 受影响行数
     */
    @Update("UPDATE stock SET total = total - #{stockCount}, available = available - #{stockCount}, version = version + 1 " +
            "WHERE sku_id = #{skuId} AND version = #{version} AND available >= #{stockCount}")
    int updateAvailableStockWithOptimisticLock(@Param("skuId") Long skuId, 
                                     @Param("version") int version, 
                                     @Param("stockCount") int stockCount);
    
    /**
     * 冻结库存（下单阶段）- 优化版：移除 version 校验以减少高并发下的冲突
     * @param skuId SKU ID
     * @param quantity 冻结数量
     * @return 受影响行数
     */
    @Update("UPDATE stock SET " +
            "available = available - #{quantity}, " +
            "frozen = frozen + #{quantity}, " +
            "version = version + 1 " +
            "WHERE sku_id = #{skuId} AND available >= #{quantity}")
    int freezeStockWithoutVersion(@Param("skuId") Long skuId, 
                                 @Param("quantity") Integer quantity);
    
    /**
     * 使用原子更新扣减可用库存（无版本号版）
     * @param skuId SKU ID
     * @param stockCount 扣减数量
     * @return 受影响行数
     */
    @Update("UPDATE stock SET total = total - #{stockCount}, available = available - #{stockCount}, version = version + 1 " +
            "WHERE sku_id = #{skuId} AND available >= #{stockCount}")
    int deductStockWithoutVersion(@Param("skuId") Long skuId, @Param("stockCount") int stockCount);

    /**
     * 扣减冻结库存（支付成功时）- 优化版
     */
    @Update("UPDATE stock SET " +
            "total = total - #{quantity}, " +
            "frozen = frozen - #{quantity}, " +
            "version = version + 1 " +
            "WHERE sku_id = #{skuId} AND frozen >= #{quantity}")
    int deductFrozenStockWithoutVersion(@Param("skuId") Long skuId, @Param("quantity") Integer quantity);
    
    /**
     * 回滚冻结库存（订单取消时）- 优化版
     */
    @Update("UPDATE stock SET " +
            "available = available + #{quantity}, " +
            "frozen = frozen - #{quantity}, " +
            "version = version + 1 " +
            "WHERE sku_id = #{skuId} AND frozen >= #{quantity}")
    int rollbackFrozenStockWithoutVersion(@Param("skuId") Long skuId, @Param("quantity") Integer quantity);

    /**
     * 使用乐观锁回滚库存
     * @param skuId SKU ID
     * @param version 版本号
     * @param amount 回滚数量
     * @return 受影响行数
     */
    @Update("UPDATE stock SET total = total + #{amount}, available = available + #{amount}, version = version + 1 " +
            "WHERE sku_id = #{skuId} AND version = #{version}")
    int rollbackStockWithOptimisticLock(@Param("skuId") Long skuId, 
                                      @Param("version") int version, 
                                      @Param("amount") int amount);
    
    /**
     * 获取所有 SKU ID
     * @return 所有 SKU ID 列表
     */
    @Select("SELECT sku_id FROM stock")
    List<String> getAllSkuIds();

    /**
     * 根据 SKU ID 获取可用库存数量
     * @param skuId SKU ID
     * @return 可用库存数量
     */
    @Select("SELECT available FROM stock WHERE sku_id = #{skuId}")
    Integer getStockCountBySkuId(@Param("skuId") Long skuId);
}