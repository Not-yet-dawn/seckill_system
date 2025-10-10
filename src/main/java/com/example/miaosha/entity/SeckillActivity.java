package com.example.miaosha.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@TableName("seckill_activity")
public class SeckillActivity implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId("seckill_id")
    private Long seckillId;

    private Long spuId;

    private String activityName;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private Integer status;
}