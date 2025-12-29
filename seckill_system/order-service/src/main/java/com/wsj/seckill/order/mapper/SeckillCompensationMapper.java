package com.wsj.seckill.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.wsj.seckill.order.entity.SeckillCompensation;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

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
    List<SeckillCompensation> selectListByStatus(@Param("status") Integer status);

    /**
     * 批量插入补偿记录
     * @param list 补偿记录列表
     * @return 插入行数
     */
    int insertBatch(@Param("list") List<SeckillCompensation> list);
}