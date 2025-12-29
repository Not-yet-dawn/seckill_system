package com.wsj.seckill.common.dto;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * SPU DTO
 */
@Data
public class SpuDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private Long id;
    private String name;
    private String brand;
    private String description;
    private String coverImageUrl;
    private Long categoryId;
    private List<SkuDTO> skus;
}
