package com.wsj.seckill.stock.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 库存操作日志实体
 */
@Data
@TableName("stock_operation_log")
public class StockOperationLog {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String bizRefId;
    private Long orderNo;
    private Long skuId;
    private Integer amount;
    private Integer operation;
    private Integer source;
    private Long operatorId;
    private String remark;
    private LocalDateTime createTime;
}