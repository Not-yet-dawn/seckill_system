package com.wsj.seckill.stock.service.impl;

import com.wsj.seckill.common.util.SnowflakeIdUtil;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wsj.seckill.stock.entity.SeckillCompensation;
import com.wsj.seckill.stock.mapper.SeckillCompensationMapper;
import com.wsj.seckill.stock.service.CompensationService;
import com.wsj.seckill.stock.service.StockService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
@Slf4j
public class CompensationServiceImpl implements CompensationService {

    @Autowired
    private SeckillCompensationMapper compensationMapper;

    @Autowired
    private StockService stockService;

    @Autowired
    @Qualifier("stockSnowflakeIdUtil")
    private SnowflakeIdUtil stockSnowflakeIdUtil;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    public boolean processCompensation(String orderId, String skuId, int quantity) {
        try {
            // 查找补偿记录
            SeckillCompensation compensation = compensationMapper.selectByOrderNo(Long.valueOf(orderId));
            if (compensation == null) {
                log.warn("未找到补偿记录，订单号: {}", orderId);
                return false;
            }

            // 检查补偿状态
            if (compensation.getStatus() != 0) {
                log.warn("补偿任务状态不正确，订单号: {}, 状态: {}", orderId, compensation.getStatus());
                return false;
            }

            // 回滚库存
            stockService.rollbackStock(skuId, quantity);
            
            // 更新补偿记录状态
            compensation.setStatus(1); // 已处理
            compensation.setUpdateTime(LocalDateTime.now());
            compensationMapper.updateById(compensation);
            
            log.info("补偿任务处理成功，订单号: {}", orderId);
            return true;
        } catch (Exception e) {
            log.error("处理补偿任务时发生异常，订单号: {}", orderId, e);
            
            // 更新补偿记录状态为失败
            try {
                SeckillCompensation compensation = compensationMapper.selectByOrderNo(Long.valueOf(orderId));
                if (compensation != null) {
                    compensation.setStatus(2); // 失败
                    compensation.setLastError(e.getMessage());
                    compensation.setRetryCount(compensation.getRetryCount() + 1);
                    compensation.setNextRetryTime(LocalDateTime.now().plusMinutes(5)); // 5分钟后重试
                    compensation.setUpdateTime(LocalDateTime.now());
                    compensationMapper.updateById(compensation);
                }
            } catch (Exception ex) {
                log.error("更新补偿记录状态时发生异常，订单号: {}", orderId, ex);
            }
            
            return false;
        }
    }

    @Override
    public int retryFailedCompensations(int maxRetryCount) {
        // 查找待处理的失败补偿任务
        List<SeckillCompensation> failedCompensations = compensationMapper.selectFailedCompensations(LocalDateTime.now());
        
        int processedCount = 0;
        for (SeckillCompensation compensation : failedCompensations) {
            // 检查重试次数是否超过限制
            if (compensation.getRetryCount() >= maxRetryCount) {
                log.warn("补偿任务重试次数超过限制，订单号: {}", compensation.getOrderNo());
                continue;
            }
            
            // 检查是否到达下次重试时间
            if (compensation.getNextRetryTime() != null && 
                compensation.getNextRetryTime().isAfter(LocalDateTime.now())) {
                continue;
            }
            
            // 解析 quantity
            int quantity = 1;
            try {
                if (compensation.getCompensationData() != null) {
                    JsonNode node = objectMapper.readTree(compensation.getCompensationData());
                    if (node.has("quantity")) {
                        quantity = node.get("quantity").asInt();
                    }
                }
            } catch (Exception e) {
                log.error("解析补偿数据异常，ID: {}", compensation.getId(), e);
            }

            // 根据补偿任务类型重新处理
            boolean success = false;
            if (compensation.getCompensationType() != null && compensation.getCompensationType() == 1) {
                // 支付成功补偿任务 (库存扣减)
                success = processPaidCompensation(
                    String.valueOf(compensation.getOrderNo()), 
                    String.valueOf(compensation.getSkuId()), 
                    quantity
                );
            } else if (compensation.getCompensationType() != null && compensation.getCompensationType() == 2) {
                // 订单取消补偿任务 (库存回补)
                success = processCancelCompensation(
                    String.valueOf(compensation.getOrderNo()), 
                    String.valueOf(compensation.getSkuId()), 
                    quantity
                );
            } else {
                // 默认补偿任务
                success = processCompensation(
                    String.valueOf(compensation.getOrderNo()), 
                    String.valueOf(compensation.getSkuId()), 
                    quantity
                );
            }
            
            if (success) {
                processedCount++;
            }
        }
        
        return processedCount;
    }
    
    @Override
    public SeckillCompensation createCompensation(String orderNo, String skuId, String userId, int quantity) {
        try {
            // 检查是否已经存在补偿记录
            SeckillCompensation existing = compensationMapper.selectByOrderNo(Long.valueOf(orderNo));
            if (existing != null) {
                log.warn("补偿记录已存在，订单号: {}", orderNo);
                return existing;
            }
            
            // 创建新的补偿记录
            SeckillCompensation compensation = new SeckillCompensation();
            compensation.setId(stockSnowflakeIdUtil.nextId()); // 设置 ID
            compensation.setOrderNo(Long.valueOf(orderNo));
            compensation.setSkuId(Long.valueOf(skuId));
            compensation.setUserId(Long.valueOf(userId));
            compensation.setCompensationData("{\"quantity\":" + quantity + "}");
            compensation.setStatus(0); // 待处理
            compensation.setCompensationType(0); // 默认类型
            compensation.setRetryCount(0);
            compensation.setMaxRetryCount(3);
            compensation.setCreateTime(LocalDateTime.now());
            compensation.setUpdateTime(LocalDateTime.now());
            
            compensationMapper.insert(compensation);
            
            log.info("创建补偿记录成功，订单号: {}", orderNo);
            return compensation;
        } catch (Exception e) {
            log.error("创建补偿记录异常，订单号: {}", orderNo, e);
            return null;
        }
    }
    
    @Override
    public boolean processPaidCompensation(String orderId, String skuId, int quantity) {
        try {
            // 查找补偿记录
            SeckillCompensation compensation = compensationMapper.selectByOrderNo(Long.valueOf(orderId));
            if (compensation == null) {
                log.warn("未找到补偿记录，订单号: {}", orderId);
                return false;
            }

            // 检查补偿状态
            if (compensation.getStatus() != 0) {
                log.warn("补偿任务状态不正确，订单号: {}, 状态: {}", orderId, compensation.getStatus());
                return false;
            }

            // 扣减冻结库存
            boolean success = stockService.deductFrozenStock(skuId, quantity, orderId);
            
            if (success) {
                // 更新补偿记录状态
                compensation.setStatus(1); // 已处理
                compensation.setUpdateTime(LocalDateTime.now());
                compensationMapper.updateById(compensation);
                
                log.info("支付成功补偿任务处理成功，订单号: {}", orderId);
                return true;
            } else {
                // 更新补偿记录状态为失败
                compensation.setStatus(2); // 失败
                compensation.setLastError("扣减冻结库存失败");
                compensation.setRetryCount(compensation.getRetryCount() + 1);
                compensation.setNextRetryTime(LocalDateTime.now().plusMinutes(5)); // 5分钟后重试
                compensation.setUpdateTime(LocalDateTime.now());
                compensationMapper.updateById(compensation);
                
                log.warn("支付成功补偿任务处理失败，订单号: {}", orderId);
                return false;
            }
        } catch (Exception e) {
            log.error("处理支付成功补偿任务时发生异常，订单号: {}", orderId, e);
            
            // 更新补偿记录状态为失败
            try {
                SeckillCompensation compensation = compensationMapper.selectByOrderNo(Long.valueOf(orderId));
                if (compensation != null) {
                    compensation.setStatus(2); // 失败
                    compensation.setLastError(e.getMessage());
                    compensation.setRetryCount(compensation.getRetryCount() + 1);
                    compensation.setNextRetryTime(LocalDateTime.now().plusMinutes(5)); // 5分钟后重试
                    compensation.setUpdateTime(LocalDateTime.now());
                    compensationMapper.updateById(compensation);
                }
            } catch (Exception ex) {
                log.error("更新补偿记录状态时发生异常，订单号: {}", orderId, ex);
            }
            
            return false;
        }
    }
    
    @Override
    public boolean processCancelCompensation(String orderId, String skuId, int quantity) {
        try {
            // 查找补偿记录
            SeckillCompensation compensation = compensationMapper.selectByOrderNo(Long.valueOf(orderId));
            if (compensation == null) {
                log.warn("未找到补偿记录，订单号: {}", orderId);
                return false;
            }

            // 检查补偿状态
            if (compensation.getStatus() != 0) {
                log.warn("补偿任务状态不正确，订单号: {}, 状态: {}", orderId, compensation.getStatus());
                return false;
            }

            // 回滚冻结库存
            boolean success = stockService.rollbackFrozenStock(skuId, quantity, orderId);
            
            if (success) {
                // 更新补偿记录状态
                compensation.setStatus(1); // 已处理
                compensation.setUpdateTime(LocalDateTime.now());
                compensationMapper.updateById(compensation);
                
                log.info("订单取消补偿任务处理成功，订单号: {}", orderId);
                return true;
            } else {
                // 更新补偿记录状态为失败
                compensation.setStatus(2); // 失败
                compensation.setLastError("回滚冻结库存失败");
                compensation.setRetryCount(compensation.getRetryCount() + 1);
                compensation.setNextRetryTime(LocalDateTime.now().plusMinutes(5)); // 5分钟后重试
                compensation.setUpdateTime(LocalDateTime.now());
                compensationMapper.updateById(compensation);
                
                log.warn("订单取消补偿任务处理失败，订单号: {}", orderId);
                return false;
            }
        } catch (Exception e) {
            log.error("处理订单取消补偿任务时发生异常，订单号: {}", orderId, e);
            
            // 更新补偿记录状态为失败
            try {
                SeckillCompensation compensation = compensationMapper.selectByOrderNo(Long.valueOf(orderId));
                if (compensation != null) {
                    compensation.setStatus(2); // 失败
                    compensation.setLastError(e.getMessage());
                    compensation.setRetryCount(compensation.getRetryCount() + 1);
                    compensation.setNextRetryTime(LocalDateTime.now().plusMinutes(5)); // 5分钟后重试
                    compensation.setUpdateTime(LocalDateTime.now());
                    compensationMapper.updateById(compensation);
                }
            } catch (Exception ex) {
                log.error("更新补偿记录状态时发生异常，订单号: {}", orderId, ex);
            }
            
            return false;
        }
    }
}