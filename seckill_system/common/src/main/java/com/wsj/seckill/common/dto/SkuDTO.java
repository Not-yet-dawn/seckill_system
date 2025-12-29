package com.wsj.seckill.common.dto;

import lombok.Data;
import java.io.Serializable;
import java.math.BigInteger;
import java.time.LocalDateTime;

/**
 * SKU DTO
 */
@Data
public class SkuDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private String name;
    private String description;
    private BigInteger price;
    private Integer stock;
    private Long categoryId;
    private Long spuId;
    private String seckillPrice;
    private String specJson;

    // 秒杀活动相关信息
    private Long activityId;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private Integer activityStatus;
}