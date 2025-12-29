package com.wsj.seckill.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wsj.seckill.order.entity.StockOperationLog;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 库存操作日志 Mapper：提供库存操作日志的CRUD操作
 * 支持基于bizRefId的幂等性检查
 */
public interface StockOperationLogMapper extends BaseMapper<StockOperationLog> {
    
    /**
     * 根据业务幂等ID查询操作日志
     * @param bizRefId 业务幂等ID
     * @return 操作日志
     */
    @Select("SELECT id, biz_ref_id, order_no, sku_id, amount, operation, source, operator_id, remark, create_time FROM stock_operation_log WHERE biz_ref_id = #{bizRefId}")
    StockOperationLog selectByBizRefId(@Param("bizRefId") String bizRefId);
    
    /**
     * 根据订单号查询操作日志
     * @param orderNo 订单号
     * @return 操作日志
     */
    @Select("SELECT id, biz_ref_id, order_no, sku_id, amount, operation, source, operator_id, remark, create_time FROM stock_operation_log WHERE order_no = #{orderNo}")
    StockOperationLog selectByOrderNo(@Param("orderNo") Long orderNo);

    /**
     * 批量插入库存操作日志
     * @param list 日志列表
     */
    void insertBatch(@Param("list") java.util.List<StockOperationLog> list);
}