package com.wsj.seckill.stock.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 秒杀补偿实体
 */
@Data
@TableName("seckill_compensation")
public class SeckillCompensation {
    @TableId(type = IdType.INPUT)
    private Long id;
    private Long orderNo;
    private Long skuId;
    private Long userId;
    private Integer compensationType;
    private Integer status;
    private Integer retryCount;
    private Integer maxRetryCount;
    private LocalDateTime nextRetryTime;
    private String lastError;
    private String compensationData;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
