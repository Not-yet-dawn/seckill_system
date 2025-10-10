package com.example.miaosha.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

@Data
@TableName("seckill_sku")
public class SeckillSku implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId("seckill_sku_id")
    private Long seckillSkuId;

    private Long seckillId;

    private Long skuId;

    private BigDecimal seckillPrice;

    private Integer seckillStock;

    @Version
    private Long version;
}