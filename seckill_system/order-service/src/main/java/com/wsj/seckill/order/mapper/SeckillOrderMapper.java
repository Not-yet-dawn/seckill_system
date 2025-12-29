package com.wsj.seckill.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wsj.seckill.order.entity.SeckillOrder;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.Date;
import java.util.List;

/**
 * 订单 Mapper：@Mapper, 继承 BaseMapper<SeckillOrder>, 自定义方法 selectByOrderNo (查询状态),
 * selectPendingOrdersByTime (Job 扫描, 基于 idx_order_status_created)
 */
public interface SeckillOrderMapper extends BaseMapper<SeckillOrder> {
    
    /**
     * 根据订单号查询订单
     * @param orderNo 订单号
     * @return 订单信息
     */
    @Select("SELECT order_no, user_id, sku_id, activity_id, price, quantity, total_amount, status, create_time, update_time FROM seckill_order WHERE order_no = #{orderNo}")
    SeckillOrder selectByOrderNo(@Param("orderNo") Long orderNo);

    /**
     * 根据用户ID查询订单列表（带分页）
     * @param userId 用户ID
     * @param offset 偏移量
     * @param limit 每页数量
     * @return 订单列表
     */
    @Select("SELECT order_no, user_id, sku_id, activity_id, price, quantity, total_amount, status, create_time, update_time FROM seckill_order WHERE user_id = #{userId} ORDER BY create_time DESC LIMIT #{offset}, #{limit}")
    List<SeckillOrder> selectByUserIdPaged(@Param("userId") Long userId, @Param("offset") Integer offset, @Param("limit") Integer limit);
    
    /**
     * 查询超时的 PENDING 订单 (Job 扫描)
     * @param timeoutTime 超时时间
     * @return 订单列表
     */
    @Select("SELECT order_no, user_id, sku_id, activity_id, price, quantity, total_amount, status, create_time, update_time FROM seckill_order WHERE status = 0 AND create_time < #{timeoutTime}")
    List<SeckillOrder> selectPendingOrdersByTime(@Param("timeoutTime") Date timeoutTime);

    /**
     * 根据订单号更新订单状态
     * @param order 订单信息
     */
    @Update("UPDATE seckill_order SET status = #{status}, update_time = #{updateTime} WHERE order_no = #{orderNo}")
    void updateByOrderNo(SeckillOrder order);

    /**
     * 批量查询订单
     * @param orderNos 订单号列表
     * @return 订单列表
     */
    List<SeckillOrder> selectBatchByOrderNos(@Param("orderNos") List<Long> orderNos);

    /**
     * 批量插入订单 (使用 XML 实现高效的多行插入)
     * @param list 订单列表
     * @return 插入行数
     */
    int insertBatch(@Param("list") List<SeckillOrder> list);
}