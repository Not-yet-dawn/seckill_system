package com.wsj.seckill.stock.service.impl;

import com.alibaba.fastjson.JSON;
import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.stock.service.RedisScriptService;
import com.wsj.seckill.stock.service.SeckillService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class SeckillServiceImpl implements SeckillService {

    @Autowired
    private RedisScriptService redisScriptService;

    @Override
    public boolean processSeckill(OrderDTO orderDTO) {
        try {
            // 将订单信息转换为JSON字符串
            String orderJson = JSON.toJSONString(orderDTO);
            
            // 执行Redis Lua脚本进行原子性库存扣减和入队操作
            Long result = redisScriptService.executeDeductStockAndEnqueue(
                orderDTO.getSkuId(), 
                orderJson, 
                3600 // 幂等Key过期时间1小时
            );
            
            // 根据执行结果进行处理
            if (result == 1) {
                if (log.isDebugEnabled()) {
                    log.debug("秒杀请求处理成功，订单号: {}", orderDTO.getOrderNo());
                }
                return true;
            } else if (result == 0) {
                log.warn("重复的秒杀请求，订单号: {}", orderDTO.getOrderNo());
                return false;
            } else if (result == -1) {
                log.warn("库存不足，订单号: {}", orderDTO.getOrderNo());
                return false;
            } else {
                log.error("秒杀请求处理异常，订单号: {}, 返回码: {}", orderDTO.getOrderNo(), result);
                return false;
            }
        } catch (Exception e) {
            log.error("处理秒杀请求时发生异常，订单号: {}", orderDTO.getOrderNo(), e);
            return false;
        }
    }
}