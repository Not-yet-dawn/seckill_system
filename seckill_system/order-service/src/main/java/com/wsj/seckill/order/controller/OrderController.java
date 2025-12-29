package com.wsj.seckill.order.controller;

import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.common.dto.ResultDTO;
import com.wsj.seckill.common.dto.SkuDTO;
import com.wsj.seckill.common.dubbo.SkuQueryService;
import com.wsj.seckill.order.service.OrderService;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import java.util.List;

/**
 * 订单控制器
 */
@RestController
@RequestMapping("/order")
public class OrderController {
    
    @Autowired
    private OrderService orderService;

    @DubboReference(check = false, timeout = 3000, retries = 0, loadbalance = "shortestresponse", connections = 20)
    private SkuQueryService skuQueryService;
    
    @GetMapping("/ping")
    public String ping() {
        return "pong";
    }
    
    /**
     * 获取所有活跃的秒杀商品（测试用）
     */
    @GetMapping("/active-skus")
    public ResultDTO<List<SkuDTO>> getActiveSkus() {
        try {
            List<SkuDTO> skus = skuQueryService.listActiveSkus();
            return ResultDTO.<List<SkuDTO>>builder()
                    .code(200)
                    .data(skus)
                    .build();
        } catch (Exception e) {
            return ResultDTO.<List<SkuDTO>>builder()
                    .code(500)
                    .msg("获取失败: " + e.getMessage())
                    .build();
        }
    }

    /**
     * 秒杀下单接口
     * @param orderDTO 订单信息
     * @return 下单结果
     */
    @PostMapping("/seckill")
    public ResultDTO<String> seckill(@RequestBody OrderDTO orderDTO, @RequestHeader("X-User-Id") String userId) {
        try {
            orderDTO.setUserId(userId);
            String orderNo = orderService.createOrder(orderDTO);
            return ResultDTO.<String>builder()
                    .code(200)
                    .msg("下单成功")
                    .data(orderNo)
                    .build();
        } catch (com.wsj.seckill.common.exception.BusinessException e) {
            return ResultDTO.<String>builder()
                    .code(e.getCode() != 0 ? e.getCode() : 500)
                    .msg("下单失败: " + e.getMessage())
                    .build();
        } catch (Exception e) {
            org.slf4j.LoggerFactory.getLogger(OrderController.class).error("下单系统异常", e);
            return ResultDTO.<String>builder()
                    .code(500)
                    .msg("下单失败: " + e.getClass().getSimpleName() + ": " + e.getMessage())
                    .build();
        }
    }
    
    /**
     * 取消订单接口
     * @param orderNo 订单号
     * @return 取消结果
     */
    @PostMapping("/cancel/{orderNo}")
    public ResultDTO<String> cancel(@PathVariable String orderNo) {
        try {
            orderService.cancelOrder(orderNo);
            return ResultDTO.<String>builder()
                    .code(200)
                    .msg("订单已取消")
                    .data(orderNo)
                    .build();
        } catch (Exception e) {
            return ResultDTO.<String>builder()
                    .code(500)
                    .msg("取消失败: " + e.getMessage())
                    .build();
        }
    }
    
    /**
     * 支付订单接口（模拟支付）
     * @param orderNo 订单号
     * @return 支付结果
     */
    @PostMapping("/pay/{orderNo}")
    public ResultDTO<String> pay(@PathVariable String orderNo) {
        try {
            orderService.updateOrderStatus(orderNo, 1); // 1-已支付
            return ResultDTO.<String>builder()
                    .code(200)
                    .msg("支付成功")
                    .data(orderNo)
                    .build();
        } catch (Exception e) {
            return ResultDTO.<String>builder()
                    .code(500)
                    .msg("支付失败: " + e.getMessage())
                    .build();
        }
    }
    
    /**
     * 查询订单状态接口
     * @param orderNo 订单号
     * @return 订单状态
     */
    @GetMapping("/status/{orderNo}")
    public ResultDTO<OrderDTO> getOrderStatus(@PathVariable String orderNo) {
        try {
            OrderDTO orderDTO = orderService.queryOrderStatus(orderNo);
            if (orderDTO == null) {
                return ResultDTO.<OrderDTO>builder()
                        .code(404)
                        .msg("订单不存在")
                        .build();
            }
            return ResultDTO.<OrderDTO>builder()
                    .code(200)
                    .data(orderDTO)
                    .build();
        } catch (Exception e) {
            return ResultDTO.<OrderDTO>builder()
                    .code(500)
                    .msg("查询失败: " + e.getMessage())
                    .build();
        }
    }

    /**
     * 获取用户订单列表
     * @param userId 用户ID
     * @return 订单列表
     */
    @GetMapping("/list")
    public ResultDTO<List<OrderDTO>> getOrderList(@RequestHeader("X-User-Id") String userId) {
        try {
            List<OrderDTO> orders = orderService.getOrdersByUserId(userId);
            return ResultDTO.<List<OrderDTO>>builder()
                    .code(200)
                    .data(orders)
                    .build();
        } catch (Exception e) {
            return ResultDTO.<List<OrderDTO>>builder()
                    .code(500)
                    .msg("获取订单列表失败: " + e.getMessage())
                    .build();
        }
    }
}