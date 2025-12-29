package com.wsj.seckill.common.dubbo;

import com.wsj.seckill.common.dto.SkuDTO;

/**
 * SKU查询服务接口
 */
public interface SkuQueryService {
    /**
     * 根据SKU ID获取SKU信息
     * @param skuId SKU ID
     * @return SKU信息
     */
    SkuDTO getSkuById(Long skuId);
    
    /**
     * 检查SPU是否存在
     * @param spuId SPU ID
     * @return 是否存在
     */
    boolean checkSpuExists(Long spuId);

    /**
     * 获取所有活跃的秒杀SKU（测试用）
     * @return SKU列表
     */
    java.util.List<SkuDTO> listActiveSkus();

    /**
     * 根据SPU ID获取包含SKU列表的SPU详情
     * @param spuId SPU ID
     * @return SPU详情
     */
    com.wsj.seckill.common.dto.SpuDTO getSpuDetailById(Long spuId);

    /**
     * 获取所有活跃的秒杀SPU列表
     * @return SPU列表
     */
    java.util.List<com.wsj.seckill.common.dto.SpuDTO> listActiveSpus();
}