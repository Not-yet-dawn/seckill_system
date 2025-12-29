package com.wsj.seckill.stock.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wsj.seckill.stock.entity.StockOperationLog;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import java.util.List;

/**
 * 库存操作日志 Mapper：@Mapper, 继承 BaseMapper<StockOperationLog>, 提供 insertSelective
 * (插入扣减记录, 依赖 uk_stocklog_order_sku 唯一约束保证幂等), selectByOrderNoSkuId (幂等查询)
 */
public interface StockOperationLogMapper extends BaseMapper<StockOperationLog> {
    
    /**
     * 批量插入操作日志
     * @param list 日志列表
     * @return 插入数量
     */
    int insertBatch(@Param("list") List<StockOperationLog> list);

    /**
     * 根据订单号和 SKU ID 查询操作日志
     * @param orderNo 订单号
     * @param skuId SKU ID
     * @return 操作日志
     */
    @Select("SELECT id, biz_ref_id, order_no, sku_id, amount, operation, source, operator_id, remark, create_time FROM stock_operation_log WHERE order_no = #{orderNo} AND sku_id = #{skuId}")
    StockOperationLog selectByOrderNoSkuId(@Param("orderNo") Long orderNo, @Param("skuId") Long skuId);
    
    /**
     * 根据订单号和 SKU ID 查询操作日志（与 selectByOrderNoSkuId 相同）
     * @param orderNo 订单号
     * @param skuId SKU ID
     * @return 操作日志
     */
    @Select("SELECT id, biz_ref_id, order_no, sku_id, amount, operation, source, operator_id, remark, create_time FROM stock_operation_log WHERE order_no = #{orderNo} AND sku_id = #{skuId}")
    StockOperationLog selectByOrderNoAndSkuId(@Param("orderNo") Long orderNo, @Param("skuId") Long skuId);
}