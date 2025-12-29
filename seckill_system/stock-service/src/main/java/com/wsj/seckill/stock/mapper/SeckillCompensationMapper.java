package com.wsj.seckill.stock.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wsj.seckill.stock.entity.SeckillCompensation;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 补偿 Mapper：@Mapper, 继承 BaseMapper<SeckillCompensation>, 提供 insert (补偿记录),
 * selectList (Job 查询 PENDING, 基于 idx_comp_status_created)
 */
public interface SeckillCompensationMapper extends BaseMapper<SeckillCompensation> {
    
    /**
     * 查询 PENDING 状态的补偿记录
     * @param status 状态
     * @return 补偿记录列表
     */
    @Select("SELECT id, order_no, sku_id, user_id, compensation_type, status, retry_count, max_retry_count, next_retry_time, last_error, compensation_data, create_time, update_time FROM seckill_compensation WHERE status = #{status}")
    List<SeckillCompensation> selectListByStatus(@Param("status") int status);
    
    /**
     * 根据订单号查询补偿记录
     * @param orderNo 订单号
     * @return 补偿记录
     */
    @Select("SELECT id, order_no, sku_id, user_id, compensation_type, status, retry_count, max_retry_count, next_retry_time, last_error, compensation_data, create_time, update_time FROM seckill_compensation WHERE order_no = #{orderNo}")
    SeckillCompensation selectByOrderNo(@Param("orderNo") Long orderNo);
    
    /**
     * 查询失败的补偿记录
     * @param currentTime 当前时间
     * @return 补偿记录列表
     */
    @Select("SELECT id, order_no, sku_id, user_id, compensation_type, status, retry_count, max_retry_count, next_retry_time, last_error, compensation_data, create_time, update_time FROM seckill_compensation WHERE status = 2 AND next_retry_time <= #{currentTime}")
    List<SeckillCompensation> selectFailedCompensations(@Param("currentTime") LocalDateTime currentTime);
    
    /**
     * 根据订单号和SKU ID查询补偿记录
     * @param orderNo 订单号
     * @param skuId SKU ID
     * @return 补偿记录
     */
    @Select("SELECT id, order_no, sku_id, user_id, compensation_type, status, retry_count, max_retry_count, next_retry_time, last_error, compensation_data, create_time, update_time FROM seckill_compensation WHERE order_no = #{orderNo} AND sku_id = #{skuId}")
    SeckillCompensation selectByOrderNoAndSkuId(@Param("orderNo") Long orderNo, @Param("skuId") Long skuId);
}