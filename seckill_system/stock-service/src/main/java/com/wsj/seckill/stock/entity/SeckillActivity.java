package com.wsj.seckill.stock.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigInteger;
import java.time.LocalDateTime;

@Data
@TableName("seckill_activity")
public class SeckillActivity {
    @TableId
    private Long id;
    private Long skuId;
    private String name;
    private BigInteger seckillPrice;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer totalStock;
    private Integer limitPerUser;
    private Integer status;
    private Integer maxConcurrent;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
