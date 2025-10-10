package com.example.miaosha.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;

@Data
@TableName("spu")
public class Spu implements Serializable {
    private static final long serialVersionUID = 1L;

    @TableId("spu_id")
    private Long spuId;

    private Integer brandId;

    private String spuName;

    private String spuDesc;

    private String mainImg;

    private Integer status;
}