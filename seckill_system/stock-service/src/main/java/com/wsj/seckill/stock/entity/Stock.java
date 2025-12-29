package com.wsj.seckill.stock.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 库存实体
 */
@Data
@TableName("stock")
public class Stock {
    @TableId(value = "sku_id", type = IdType.INPUT)
    private Long skuId;
    private Integer total;
    private Integer available;
    private Integer frozen;
    private Integer locked;
    private Integer version;
    private LocalDateTime updateTime;
}