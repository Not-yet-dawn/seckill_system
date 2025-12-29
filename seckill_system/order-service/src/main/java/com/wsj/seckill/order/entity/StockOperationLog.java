package com.wsj.seckill.order.entity;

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
    
    // Getters and Setters
    public Long getId() {
        return id;
    }
    
    public void setId(Long id) {
        this.id = id;
    }
    
    public String getBizRefId() {
        return bizRefId;
    }
    
    public void setBizRefId(String bizRefId) {
        this.bizRefId = bizRefId;
    }
    
    public Long getOrderNo() {
        return orderNo;
    }
    
    public void setOrderNo(Long orderNo) {
        this.orderNo = orderNo;
    }
    
    public Long getSkuId() {
        return skuId;
    }
    
    public void setSkuId(Long skuId) {
        this.skuId = skuId;
    }
    
    public Integer getAmount() {
        return amount;
    }
    
    public void setAmount(Integer amount) {
        this.amount = amount;
    }
    
    public Integer getOperation() {
        return operation;
    }
    
    public void setOperation(Integer operation) {
        this.operation = operation;
    }
    
    public Integer getSource() {
        return source;
    }
    
    public void setSource(Integer source) {
        this.source = source;
    }
    
    public Long getOperatorId() {
        return operatorId;
    }
    
    public void setOperatorId(Long operatorId) {
        this.operatorId = operatorId;
    }
    
    public String getRemark() {
        return remark;
    }
    
    public void setRemark(String remark) {
        this.remark = remark;
    }
    
    public LocalDateTime getCreateTime() {
        return createTime;
    }
    
    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
}