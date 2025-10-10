package com.example.miaosha.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("`order`")
public class Order implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId("order_id")
    private Long orderId;

    private Long preOrderId;

    private Long userId;

    private Long skuId;

    private Long seckillSkuId;

    private String specJson;

    private BigDecimal seckillPrice;

    private LocalDateTime payTime;

    private Integer status;
}