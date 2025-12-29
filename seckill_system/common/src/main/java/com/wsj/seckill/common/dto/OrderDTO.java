package com.wsj.seckill.common.dto;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 订单DTO
 */
@Data
public class OrderDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private String userId;
    private String skuId;
    private String skuName;
    private String activityId;
    private String orderNo;
    private String price;
    private Integer quantity;
    private String amount;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}