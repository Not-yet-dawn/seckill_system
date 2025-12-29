package com.wsj.seckill.stock.service;

import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.common.dto.StockDTO;
import com.wsj.seckill.stock.entity.SeckillCompensation;

/**
 * 库存服务接口：deductStock (StockDTO), rollbackStock (skuId, amount)
 */
public interface StockService {
    
    /**
     * 扣减库存
     * @param stockDTO 库存信息
     * @return 是否成功
     */
    boolean deductStock(StockDTO stockDTO);
    
    /**
     * 扣减库存
     * @param orderDTO 订单信息
     * @return 是否成功
     */
    boolean deductStock(OrderDTO orderDTO);
    
    /**
     * 回滚库存
     * @param skuId SKU ID
     * @param amount 回滚数量
     */
    void rollbackStock(String skuId, int amount);
    
    /**
     * 冻结库存（下单阶段）
     * @param skuId SKU ID
     * @param quantity 冻结数量
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean freezeStock(String skuId, int quantity, String orderNo);
    
    /**
     * 扣减冻结库存（支付成功时）
     * @param skuId SKU ID
     * @param quantity 扣减数量
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean deductFrozenStock(String skuId, int quantity, String orderNo);
    
    /**
     * 回滚冻结库存（订单取消时）
     * @param skuId SKU ID
     * @param quantity 回滚数量
     * @param orderNo 订单号
     * @return 是否成功
     */
    boolean rollbackFrozenStock(String skuId, int quantity, String orderNo);
    
    /**
     * 批量冻结库存
     * @param orderDTOList 订单列表
     */
    void freezeStockBatch(java.util.List<com.wsj.seckill.common.dto.OrderDTO> orderDTOList);

    /**
     * 根据SKU ID获取库存
     * @param skuId SKU ID
     * @return 库存数量
     */
    Integer getStockBySkuId(String skuId);
    
    /**
     * 创建补偿记录
     * @param orderDTO 订单信息
     * @return 补偿记录
     */
    SeckillCompensation createCompensation(OrderDTO orderDTO);
}