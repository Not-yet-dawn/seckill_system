package com.example.miaosha.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("seckill_pre_order")
public class SeckillPreOrder implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId("pre_order_id")
    private Long preOrderId;

    private Long userId;

    private Long seckillSkuId;

    private LocalDateTime expireTime;

    private Integer status;
}