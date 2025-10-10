package com.example.miaosha.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

@Data
@TableName("sku")
public class Sku implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId("sku_id")
    private Long skuId;

    private Long spuId;

    private String skuTitle;

    private String specJson;

    private BigDecimal originPrice;

    private Integer stockCount;

    private String skuImg;

    private Integer status;
}