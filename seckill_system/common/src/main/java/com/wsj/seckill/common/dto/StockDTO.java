package com.wsj.seckill.common.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigInteger;

/**
 * 库存DTO
 */
@Data
public class StockDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private Long skuId;
    private String skuName;
    private Integer stock;
    private Integer version;
    private BigInteger price;
    private String orderNo;
    private Integer stockCount;
    private Long spuId;
    private String seckillPrice;
    private String specJson;
    private Integer total;
    private Integer available;
    private Integer frozen;
}