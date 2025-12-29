package com.wsj.seckill.stock.controller;

import com.wsj.seckill.common.dto.ResultDTO;
import com.wsj.seckill.common.dto.SpuDTO;
import com.wsj.seckill.common.dubbo.SkuQueryService;
import com.wsj.seckill.stock.service.StockService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 库存查询控制器：@RestController @RequestMapping("/stock"), 定义 /query/{skuId} 接口查询当前库存
 * (从 Redis RAtomicLong 获取, 管理员权限 @PreAuthorize("hasRole('ADMIN')"))
 */
@RestController
@RequestMapping("/stock")
public class StockController {
    
    @Autowired
    private StockService stockService;

    @Autowired
    private SkuQueryService skuQueryService;
    
    /**
     * 查询 SKU 库存
     * @param skuId SKU ID
     * @return 库存数量
     */
    @GetMapping("/query/{skuId}")
    public ResultDTO<Integer> getStockBySkuId(@PathVariable String skuId) {
        try {
            Integer stock = stockService.getStockBySkuId(skuId);
            return ResultDTO.<Integer>builder()
                    .data(stock)
                    .build();
        } catch (Exception e) {
            return ResultDTO.<Integer>builder()
                    .code(500)
                    .msg("查询库存失败: " + e.getMessage())
                    .build();
        }
    }

    /**
     * 获取商品列表 (按 SPU 聚合)
     * @return SPU 列表
     */
    @GetMapping("/goods/list")
    public ResultDTO<List<SpuDTO>> listGoods() {
        System.out.println("Received request: /stock/goods/list");
        try {
            List<SpuDTO> spus = skuQueryService.listActiveSpus();
            System.out.println("Found active SPUs count: " + (spus != null ? spus.size() : 0));
            return ResultDTO.<List<SpuDTO>>builder()
                    .code(200)
                    .data(spus)
                    .build();
        } catch (Exception e) {
            System.err.println("Error in listGoods: " + e.getMessage());
            e.printStackTrace();
            return ResultDTO.<List<SpuDTO>>builder()
                    .code(500)
                    .msg("获取商品列表失败: " + e.getMessage())
                    .build();
        }
    }

    /**
     * 获取 SPU 详情 (包含 SKU 列表)
     * @param id SPU ID
     * @return SPU 详情
     */
    @GetMapping("/goods/detail/{id}")
    public ResultDTO<SpuDTO> getGoodsDetail(@PathVariable Long id) {
        System.out.println("Received request: /stock/goods/detail/" + id);
        try {
            SpuDTO spu = skuQueryService.getSpuDetailById(id);
            if (spu == null) {
                return ResultDTO.<SpuDTO>builder()
                        .code(404)
                        .msg("商品不存在")
                        .build();
            }
            return ResultDTO.<SpuDTO>builder()
                    .code(200)
                    .data(spu)
                    .build();
        } catch (Exception e) {
            System.err.println("Error in getGoodsDetail: " + e.getMessage());
            e.printStackTrace();
            return ResultDTO.<SpuDTO>builder()
                    .code(500)
                    .msg("获取商品详情失败: " + e.getMessage())
                    .build();
        }
    }
}