package com.wsj.seckill.stock.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigInteger;
import java.time.LocalDateTime;

@Data
@TableName("sku")
public class Sku {
    @TableId
    private Long id;
    private Long spuId;
    private String skuName;
    private String specJson;
    private BigInteger originPrice;
    private String imgUrl;
    private String albumImageUrls;
    private Integer status;
    private Double weight;
    private Double volume;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
