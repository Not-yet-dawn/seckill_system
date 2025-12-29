package com.wsj.seckill.order.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 商品分类实体
 */
@Data
@TableName("category")
public class Category {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private Long parentId;
    private Integer level;
    
    @TableField("sort_order")
    private Integer sortOrder;
    
    private Integer status;
    private String iconUrl;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    
    // 子分类列表
    @TableField(exist = false)
    private List<Category> children;
}