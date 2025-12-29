package com.wsj.seckill.stock.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("spu")
public class Spu {
    @TableId
    private Long id;
    private String name;
    private Long categoryId;
    private String brand;
    private String coverImageUrl;
    private String bannerImageUrls;
    private String description;
    private String detailHtml;
    private Integer status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
