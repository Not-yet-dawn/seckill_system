package com.wsj.seckill.order.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wsj.seckill.common.util.RedisKeyUtil;
import com.wsj.seckill.order.service.RedisStockService;
import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.common.dto.SkuDTO;
import com.wsj.seckill.order.entity.SeckillCompensation;
import com.wsj.seckill.order.entity.SeckillOrder;
import com.wsj.seckill.order.entity.StockOperationLog;
import com.wsj.seckill.order.mapper.StockOperationLogMapper;
import com.wsj.seckill.common.util.SnowflakeIdUtil;
import com.wsj.seckill.common.dubbo.SkuQueryService;
import com.wsj.seckill.common.enums.OrderStatusEnum;
import com.wsj.seckill.order.enums.ResponseCodeEnum;
import com.wsj.seckill.common.exception.BusinessException;
import com.wsj.seckill.common.exception.SeckillException;
import com.wsj.seckill.order.mapper.SeckillCompensationMapper;
import com.wsj.seckill.order.mapper.SeckillOrderMapper;
import com.wsj.seckill.order.service.OrderService;
import cn.hutool.core.util.StrUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.rocketmq.client.producer.SendCallback;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.apache.dubbo.config.annotation.DubboService;

import com.github.benmanes.caffeine.cache.Cache;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;

import javax.management.MBeanServer;
import javax.management.ObjectName;
import java.lang.management.ManagementFactory;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;
/**
 * 订单服务实现：支持订单创建和查询逻辑
 * 核心逻辑 - 校验活动/用户/限购 -> Redis SETNX 防重 -> Redisson RLock ->
 * Dubbo SkuService 校验 SKU -> Redis RAtomicLong 预扣库存 -> 
 * 本地事务 (SeckillOrderMapper.insert PENDING) -> 
 * 异步发送 RocketMQ 消息 (ORDER_CREATE_TOPIC) -> 维护Redis映射关系
 */
@Slf4j
@DubboService(interfaceClass = com.wsj.seckill.common.dubbo.OrderService.class)
@Service
public class OrderServiceImpl extends ServiceImpl<SeckillOrderMapper, SeckillOrder> implements OrderService {
    
    private final SeckillOrderMapper seckillOrderMapper;
    private final SeckillCompensationMapper seckillCompensationMapper;
    private final StockOperationLogMapper stockOperationLogMapper;
    private final StringRedisTemplate redisTemplate;
    private final SnowflakeIdUtil orderSnowflakeIdUtil;
    private final RocketMQTemplate rocketMQTemplate;
    private final RedisStockService redisStockService;
    private final ObjectMapper objectMapper;
    private final MBeanServer mBeanServer = ManagementFactory.getPlatformMBeanServer();

    // 本地缓存 SKU 信息，由 CacheConfig 提供
    @Autowired
    @Qualifier("skuCache")
    private Cache<Long, SkuDTO> skuCache;

    // 本地缓存活动状态，由 CacheConfig 提供
    @Autowired
    @Qualifier("activityCache")
    private Cache<Long, Boolean> activityCache;

    public OrderServiceImpl(SeckillOrderMapper seckillOrderMapper, 
                          SeckillCompensationMapper seckillCompensationMapper, 
                          StockOperationLogMapper stockOperationLogMapper,
                          StringRedisTemplate redisTemplate, 
                          SnowflakeIdUtil orderSnowflakeIdUtil,
                          RocketMQTemplate rocketMQTemplate,
                          RedisStockService redisStockService,
                          ObjectMapper objectMapper) {
        this.seckillOrderMapper = seckillOrderMapper;
        this.seckillCompensationMapper = seckillCompensationMapper;
        this.stockOperationLogMapper = stockOperationLogMapper;
        this.redisTemplate = redisTemplate;
        this.orderSnowflakeIdUtil = orderSnowflakeIdUtil;
        this.rocketMQTemplate = rocketMQTemplate;
        this.redisStockService = redisStockService;
        this.objectMapper = objectMapper;
    }
    
    @DubboReference(check = false, timeout = 3000, retries = 0, loadbalance = "shortestresponse", connections = 100)
    private SkuQueryService skuQueryService;
    
    @Value("${seckill.fast-mode.enabled:false}")
    private boolean fastModeEnabled;
    
    @Override
    public String createOrder(OrderDTO orderDTO) {
        String userId = orderDTO.getUserId();
        String skuId = orderDTO.getSkuId();
        String activityIdStr = orderDTO.getActivityId();
        
        long startTime = System.currentTimeMillis();
        boolean hasError = false;
        
        try {
            // 记录连接池状态
            logConnectionPoolStatus("createOrder-start");
            
            // 1. 校验基础信息（优化：提前校验，减少后续开销）
            validateOrder(orderDTO);

            // 2. 生成订单号（使用雪花算法）- 优化：使用更高效的ID生成
            String orderNoStr = String.valueOf(orderSnowflakeIdUtil.nextOrderId());
            orderDTO.setOrderNo(orderNoStr);
            
            boolean redisDeducted = false;
            String mappingKey = RedisKeyUtil.getUserOrderMappingKey(userId, skuId);
            try {
                String orderJson;
                if (!fastModeEnabled) {
                    Long skuIdLong = Long.valueOf(skuId);
                    // 优化：使用本地缓存减少远程调用
                    SkuDTO skuDTO = skuCache.get(skuIdLong, key -> skuQueryService.getSkuById(key));
                    
                    if (skuDTO == null) {
                        log.warn("商品不存在，SKU ID: {}", skuId);
                        throw new BusinessException(ResponseCodeEnum.SKU_NOT_FOUND.getCode(), "商品不存在");
                    }

                    validateActivity(orderDTO, skuDTO, LocalDateTime.now());
                    
                    // 优化：避免重复的数值转换
                    long price = skuDTO.getPrice().longValue();
                    String priceStr = String.valueOf(price);
                    orderDTO.setPrice(priceStr);
                    long expectedAmount = price * orderDTO.getQuantity();
                    
                    if (StrUtil.isBlank(orderDTO.getAmount())) {
                        orderDTO.setAmount(String.valueOf(expectedAmount));
                    } else {
                        try {
                            long actualAmount = Long.parseLong(orderDTO.getAmount());
                            if (expectedAmount != actualAmount) {
                                log.warn("订单金额校验失败，期望: {}, 实际: {}, 商品ID: {}", expectedAmount, actualAmount, skuId);
                                throw new BusinessException(ResponseCodeEnum.ORDER_AMOUNT_ERROR.getCode(), "订单金额校验失败");
                            }
                        } catch (NumberFormatException e) {
                            throw new BusinessException(ResponseCodeEnum.ORDER_AMOUNT_ERROR.getCode(), "订单金额格式错误");
                        }
                    }
                    // 优化：使用更高效的JSON序列化
                    orderJson = objectMapper.writeValueAsString(orderDTO);
                } else {
                    // FastMode 优化：预设默认值，避免条件判断
                    if (StrUtil.isBlank(orderDTO.getPrice())) {
                        orderDTO.setPrice("1");
                    }
                    if (StrUtil.isBlank(orderDTO.getAmount())) {
                        orderDTO.setAmount(orderDTO.getPrice());
                    }
                    // FastMode 优化：使用StringBuilder构建JSON，避免序列化开销
                    StringBuilder jsonBuilder = new StringBuilder(128);
                    jsonBuilder.append("{\"orderNo\":\"").append(orderNoStr)
                              .append("\",\"userId\":\"").append(userId)
                              .append("\",\"skuId\":\"").append(skuId)
                              .append("\",\"quantity\":").append(orderDTO.getQuantity())
                              .append("}");
                    orderJson = jsonBuilder.toString();
                }
                
                // 4. Redis Lua 脚本原子预扣库存 (合并了幂等、限购、库存扣减、映射记录、订单状态初始化)
                Long result = redisStockService.preDeductStock(userId, skuId, activityIdStr, orderDTO.getQuantity(), orderNoStr, orderJson);
                
                if (result == null) {
                    log.warn("Lua脚本执行失败，订单号: {}, SKU ID: {}", orderNoStr, skuId);
                    throw new BusinessException(ResponseCodeEnum.SYSTEM_ERROR.getCode(), "系统繁忙，请稍后再试");
                } else if (result != 1) {
                    // 优化：使用switch语句提高分支预测效率
                    switch (result.intValue()) {
                        case -1:
                            throw new BusinessException(ResponseCodeEnum.STOCK_INSUFFICIENT.getCode(), "库存不足");
                        case -2:
                            throw new BusinessException(ResponseCodeEnum.EXCEED_LIMIT.getCode(), "您已参加过该秒杀活动");
                        case -4:
                            throw new BusinessException(ResponseCodeEnum.DUPLICATE_ORDER.getCode(), "您已参加过该秒杀活动");
                        default:
                            log.warn("Lua脚本返回异常: {}, 订单号: {}", result, orderNoStr);
                            throw new BusinessException(ResponseCodeEnum.SYSTEM_ERROR.getCode(), "系统繁忙");
                    }
                }
                
                redisDeducted = true;

                // 5. 异步发送 RocketMQ 消息，实现削峰填谷
                // 将数据库写操作异步化，极大提升接口 QPS
                if (fastModeEnabled) {
                    // 极致性能模式：使用 oneWay 发送，减少网络交互开销
                    rocketMQTemplate.sendOneWay("ORDER_CREATE_TOPIC", orderDTO);
                } else {
                    rocketMQTemplate.asyncSend("ORDER_CREATE_TOPIC", orderDTO, new SendCallback() {
                        @Override
                        public void onSuccess(SendResult sendResult) {
                            // 消息发送成功，由消费者负责订单入库和库存扣减
                            if (log.isDebugEnabled()) {
                                log.debug("异步消息发送成功，订单号: {}", orderNoStr);
                            }
                        }

                        @Override
                        public void onException(Throwable e) {
                            log.error("异步下单消息发送失败，订单号: {}, 错误: {}", orderNoStr, e.getMessage());
                            // 注意：这里由于是异步，且响应已经返回给用户，
                            // 如果发送失败，需要有补偿机制（如扫描Redis中已扣减但无订单的数据）
                        }
                    });
                }
                
                return orderNoStr;
            } catch (BusinessException e) {
                hasError = true;
                if (redisDeducted) {
                    redisStockService.rollbackPreDeduction(userId, skuId, activityIdStr, orderDTO.getQuantity(), mappingKey);
                }
                throw e;
            } catch (Exception e) {
                hasError = true;
                log.error("创建订单异常，用户ID: {}, SKU ID: {}", userId, skuId, e);
                if (redisDeducted) {
                    redisStockService.rollbackPreDeduction(userId, skuId, activityIdStr, orderDTO.getQuantity(), mappingKey);
                }
                throw new SeckillException(ResponseCodeEnum.SYSTEM_ERROR.getCode(), "创建订单失败", e);
            }
        } finally {
            // 记录性能指标
            long responseTime = System.currentTimeMillis() - startTime;
            log.info("Order creation took {} ms", responseTime);
            
            // 记录连接池状态
            logConnectionPoolStatus("createOrder-end");
        }
    }
    
    @Override
    public OrderDTO queryOrderStatus(String orderNo) {
        // 1. 优先从 Redis 查询 (内存级别操作)
        try {
            String orderKey = RedisKeyUtil.getOrderStatusKey(orderNo);
            String orderJson = redisTemplate.opsForValue().get(orderKey);
            if (StrUtil.isNotBlank(orderJson)) {
                return objectMapper.readValue(orderJson, OrderDTO.class);
            }
        } catch (Exception e) {
            log.error("从 Redis 查询订单状态异常，订单号: {}", orderNo, e);
        }

        // 2. Redis 没查到，再查数据库 (保底)
        SeckillOrder order = seckillOrderMapper.selectByOrderNo(Long.valueOf(orderNo));
        if (order != null) {
            OrderDTO dto = convertToDTO(order);
            // 顺手补齐 Redis，方便下次查询
            try {
                String orderKey = RedisKeyUtil.getOrderStatusKey(orderNo);
                redisTemplate.opsForValue().set(orderKey, objectMapper.writeValueAsString(dto), 30, TimeUnit.MINUTES);
            } catch (Exception e) {
                log.error("补偿订单状态到 Redis 失败，订单号: {}", orderNo, e);
            }
            return dto;
        }
        return null;
    }

    @Override
    public java.util.List<OrderDTO> getOrdersByUserId(String userId) {
        // 默认第一页，10条记录
        return getOrdersByUserIdPaged(userId, 0, 10);
    }

    public java.util.List<OrderDTO> getOrdersByUserIdPaged(String userId, int offset, int limit) {
        // 1. 尝试从 Redis 获取该用户的订单号列表 (映射关系)
        // 使用 ZSet 存储，支持排序和分页
        String mappingKey = "seckill:user:orders:zset:" + userId;
        java.util.Set<String> orderNosStr = redisTemplate.opsForZSet().reverseRange(mappingKey, offset, offset + limit - 1);
        
        java.util.List<Long> orderNos = new java.util.ArrayList<>(orderNosStr.size());
        if (orderNosStr != null && !orderNosStr.isEmpty()) {
            for (String s : orderNosStr) {
                try {
                    orderNos.add(Long.valueOf(s));
                } catch (Exception ignore) {}
            }
        }

        java.util.List<SeckillOrder> orders;
        if (orderNos.isEmpty()) {
            // 2. 如果 Redis 为空，查询数据库 (降级方案)
            orders = seckillOrderMapper.selectByUserIdPaged(Long.valueOf(userId), offset, limit);
        } else {
            // 优化：批量查询数据库，避免循环查询
            orders = seckillOrderMapper.selectBatchByOrderNos(orderNos);
        }
        
        if (orders == null || orders.isEmpty()) {
            return new java.util.ArrayList<>();
        }

        // 3. 批量查询SKU信息，避免N+1问题
        java.util.List<Long> skuIds = orders.stream()
                .map(SeckillOrder::getSkuId)
                .filter(java.util.Objects::nonNull)
                .distinct()
                .collect(java.util.stream.Collectors.toList());

        java.util.Map<Long, SkuDTO> skuMap = new java.util.HashMap<>();
        if (!skuIds.isEmpty()) {
            try {
                for (Long skuId : skuIds) {
                    SkuDTO skuDTO = skuCache.get(skuId, key -> skuQueryService.getSkuById(key));
                    if (skuDTO != null) {
                        skuMap.put(skuId, skuDTO);
                    }
                }
            } catch (Exception e) {
                log.error("批量获取SKU信息失败", e);
            }
        }

        java.util.List<OrderDTO> orderDTOs = new java.util.ArrayList<>(orders.size());
        for (SeckillOrder order : orders) {
            OrderDTO dto = convertToDTOBasic(order);
            SkuDTO skuDTO = skuMap.get(order.getSkuId());
            if (skuDTO != null) {
                dto.setSkuName(skuDTO.getName());
            }
            orderDTOs.add(dto);
        }
        return orderDTOs;
    }

    private OrderDTO convertToDTOBasic(SeckillOrder order) {
        OrderDTO orderDTO = new OrderDTO();
        orderDTO.setOrderNo(String.valueOf(order.getOrderNo()));
        orderDTO.setUserId(String.valueOf(order.getUserId()));
        orderDTO.setSkuId(String.valueOf(order.getSkuId()));
        orderDTO.setActivityId(String.valueOf(order.getActivityId()));
        orderDTO.setAmount(order.getTotalAmount() != null ? order.getTotalAmount().toString() : "0");
        orderDTO.setPrice(order.getPrice() != null ? order.getPrice().toString() : "0");
        orderDTO.setQuantity(order.getQuantity());
        orderDTO.setStatus(order.getStatus());
        orderDTO.setCreateTime(order.getCreateTime());
        orderDTO.setUpdateTime(order.getUpdateTime());
        return orderDTO;
    }

    private OrderDTO convertToDTO(SeckillOrder order) {
        OrderDTO orderDTO = convertToDTOBasic(order);
        
        // 获取商品名称
        try {
            SkuDTO skuDTO = skuQueryService.getSkuById(order.getSkuId());
            if (skuDTO != null) {
                orderDTO.setSkuName(skuDTO.getName());
            }
        } catch (Exception e) {
            log.error("Failed to fetch sku info for order: {}", order.getOrderNo(), e);
        }

        return orderDTO;
    }

    @Override
    @Transactional
    public void cancelOrder(String orderNo) {
        log.info("用户主动取消订单，订单号: {}", orderNo);
        SeckillOrder order = seckillOrderMapper.selectByOrderNo(Long.valueOf(orderNo));
        if (order == null) {
            throw new BusinessException(ResponseCodeEnum.SYSTEM_ERROR.getCode(), "订单不存在");
        }

        if (order.getStatus() != OrderStatusEnum.PENDING_PAYMENT.getCode()) {
            throw new BusinessException(ResponseCodeEnum.ORDER_STATUS_ERROR.getCode(), "当前订单状态不允许取消");
        }

        // 1. 更新订单状态为已取消
        updateOrderStatus(orderNo, OrderStatusEnum.CANCELED.getCode());

        // 2. 发送取消订单消息到 RocketMQ，触发库存服务回滚库存
        try {
            // 使用 JSON 格式发送消息，包含 orderNo, userId, skuId, quantity, activityId
            java.util.Map<String, Object> messageMap = new java.util.HashMap<>(8);
            messageMap.put("orderNo", orderNo);
            messageMap.put("userId", String.valueOf(order.getUserId()));
            messageMap.put("skuId", String.valueOf(order.getSkuId()));
            messageMap.put("quantity", order.getQuantity());
            messageMap.put("activityId", String.valueOf(order.getActivityId()));
            
            String jsonMessage = objectMapper.writeValueAsString(messageMap);
            // 统一使用 ORDER_CANCELLED_TOPIC，确保所有消费者都能收到
            rocketMQTemplate.convertAndSend("ORDER_CANCELLED_TOPIC", jsonMessage);
            log.info("发送主动取消订单消息成功，订单号: {}", orderNo);
        } catch (Exception e) {
            log.error("发送主动取消订单消息失败，订单号: {}", orderNo, e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateOrderStatus(String orderId, Integer status) {
        if (log.isDebugEnabled()) {
            log.info("更新订单状态，订单号: {}, 状态: {}", orderId, status);
        }
        SeckillOrder order = new SeckillOrder();
        order.setOrderNo(Long.valueOf(orderId));
        order.setStatus(status);
        order.setUpdateTime(LocalDateTime.now());
        seckillOrderMapper.updateByOrderNo(order);

        // 如果订单支付成功，将关联的补偿任务标记为完成
        if (OrderStatusEnum.PAID.getCode() == status) {
            if (log.isDebugEnabled()) {
                log.info("订单已支付，发送支付成功消息，并更新补偿任务状态，订单号: {}", orderId);
            }
            
            // 1. 发送支付成功消息到 RocketMQ，触发库存服务扣减冻结库存
            try {
                rocketMQTemplate.convertAndSend("ORDER_PAID_TOPIC", orderId);
            } catch (Exception e) {
                log.error("发送支付成功消息失败，订单号: {}", orderId, e);
            }

            // 2. 更新补偿任务状态
            SeckillCompensation compensation = new SeckillCompensation();
            compensation.setStatus(1); // 1-已完成
            compensation.setUpdateTime(LocalDateTime.now());
            
            com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<SeckillCompensation> updateWrapper = 
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<>();
            updateWrapper.eq(SeckillCompensation::getOrderNo, Long.valueOf(orderId))
                         .eq(SeckillCompensation::getStatus, 0); // 只更新待处理的
            
            seckillCompensationMapper.update(compensation, updateWrapper);
        }
    }
    
    @Override
    public void saveOrderBatch(java.util.List<SeckillOrder> orders, 
                               java.util.List<StockOperationLog> operationLogs, 
                               java.util.List<SeckillCompensation> compensations) {
        if (orders == null || orders.isEmpty()) {
            return;
        }

        try {
            // 1. 批量插入订单 (使用自定义的高效 insertBatch)
            seckillOrderMapper.insertBatch(orders);

            // 2. 批量插入补偿任务
            if (compensations != null && !compensations.isEmpty()) {
                seckillCompensationMapper.insertBatch(compensations);
            }

            // 3. 批量插入日志 (如果开启)
            if (operationLogs != null && !operationLogs.isEmpty()) {
                stockOperationLogMapper.insertBatch(operationLogs);
            }
        } catch (Exception e) {
            handleDuplicateEntry(e, orders);
        }
    }

    private void handleDuplicateEntry(Exception e, java.util.List<SeckillOrder> orders) {
        // 检查是否是主键冲突 (Duplicate entry)
        String message = e.getMessage();
        Throwable cause = e.getCause();
        boolean isDuplicate = (message != null && (message.contains("Duplicate entry") || message.contains("PRIMARY")))
                || (cause != null && cause.getMessage() != null && (cause.getMessage().contains("Duplicate entry") || cause.getMessage().contains("PRIMARY")));
        
        if (isDuplicate) {
            if (log.isDebugEnabled()) {
                log.debug("批量保存订单存在重复数据，忽略冲突。订单号: {}", orders.get(0).getOrderNo());
            }
            return;
        }
        log.error("批量保存订单失败", e);
        throw new BusinessException(ResponseCodeEnum.SYSTEM_ERROR.getCode(), "批量保存订单失败: " + e.getMessage());
    }

    /**
     * 校验订单基础信息
     * @param orderDTO 订单信息
     */
    private void validateOrder(OrderDTO orderDTO) {
        if (orderDTO == null) {
            throw new BusinessException(ResponseCodeEnum.PARAM_ERROR.getCode(), "订单信息不能为空");
        }
        
        if (StrUtil.isBlank(orderDTO.getUserId()) || StrUtil.isBlank(orderDTO.getSkuId()) || 
            orderDTO.getQuantity() == null || StrUtil.isBlank(orderDTO.getActivityId())) {
            throw new BusinessException(ResponseCodeEnum.PARAM_ERROR.getCode(), "订单信息不完整");
        }
        
        // 校验数量
        if (orderDTO.getQuantity() <= 0) {
            throw new BusinessException(ResponseCodeEnum.PARAM_ERROR.getCode(), "购买数量必须大于0");
        }
    }

    /**
     * 校验秒杀活动有效性及时间
     * @param orderDTO 订单信息
     * @param skuDTO 商品信息
     * @param now 当前时间
     */
    private void validateActivity(OrderDTO orderDTO, SkuDTO skuDTO, LocalDateTime now) {
        Long activityId = Long.valueOf(orderDTO.getActivityId());
        
        // 1. 校验活动ID是否匹配
        if (skuDTO.getActivityId() == null || !skuDTO.getActivityId().equals(activityId)) {
            log.warn("秒杀活动校验失败，期望活动ID: {}, 实际活动ID: {}", activityId, skuDTO.getActivityId());
            throw new BusinessException(ResponseCodeEnum.ACTIVITY_NOT_FOUND.getCode(), "秒杀活动不匹配或已结束");
        }
        
        // 2. 校验活动状态
        if (skuDTO.getActivityStatus() == null || skuDTO.getActivityStatus() != 1) {
            log.warn("秒杀活动状态异常，活动ID: {}, 状态: {}", activityId, skuDTO.getActivityStatus());
            throw new BusinessException(ResponseCodeEnum.ACTIVITY_NOT_OPEN.getCode(), "秒杀活动未开启");
        }
        
        // 3. 校验活动时间
        if (skuDTO.getStartTime() != null && now.isBefore(skuDTO.getStartTime())) {
            log.warn("秒杀活动未开始，活动ID: {}, 开始时间: {}", activityId, skuDTO.getStartTime());
            throw new BusinessException(ResponseCodeEnum.SECKILL_NOT_STARTED.getCode(), "秒杀活动尚未开始");
        }
        if (skuDTO.getEndTime() != null && now.isAfter(skuDTO.getEndTime())) {
            log.warn("秒杀活动已结束，活动ID: {}, 结束时间: {}", activityId, skuDTO.getEndTime());
            throw new BusinessException(ResponseCodeEnum.SECKILL_ENDED.getCode(), "秒杀活动已结束");
        }
    }
    
    /**
     * 记录连接池状态用于监控
     */
    private void logConnectionPoolStatus(String operation) {
        try {
            // HikariCP连接池监控
            ObjectName hikariPoolName = new ObjectName("com.zaxxer.hikari:type=Pool*");
            var hikariPools = mBeanServer.queryNames(hikariPoolName, null);
            if (!hikariPools.isEmpty()) {
                ObjectName poolName = hikariPools.iterator().next();
                Integer activeConnections = (Integer) mBeanServer.getAttribute(poolName, "ActiveConnections");
                Integer totalConnections = (Integer) mBeanServer.getAttribute(poolName, "TotalConnections");
                Integer idleConnections = (Integer) mBeanServer.getAttribute(poolName, "IdleConnections");
                
                if (log.isDebugEnabled()) {
                    log.debug("DB连接池状态 [{}] - Active: {}, Total: {}, Idle: {}", 
                             operation, activeConnections, totalConnections, idleConnections);
                }
                
                // 连接池使用率过高时记录警告
                if (totalConnections > 0 && activeConnections != null) {
                    double usage = (double) activeConnections / totalConnections;
                    if (usage > 0.8) {
                        log.warn("数据库连接池使用率过高: {}%, Active: {}, Total: {}", 
                                Math.round(usage * 100), activeConnections, totalConnections);
                    }
                }
            }
            
            // Redis连接池监控
            ObjectName redisPoolName = new ObjectName("org.apache.commons.pool2:type=GenericObjectPool,name=pool");
            if (mBeanServer.isRegistered(redisPoolName)) {
                Integer redisActive = (Integer) mBeanServer.getAttribute(redisPoolName, "NumActive");
                Integer redisIdle = (Integer) mBeanServer.getAttribute(redisPoolName, "NumIdle");
                
                if (log.isDebugEnabled()) {
                    log.debug("Redis连接池状态 [{}] - Active: {}, Idle: {}", 
                             operation, redisActive, redisIdle);
                }
            }
            
        } catch (Exception e) {
            log.debug("获取连接池状态失败: {}", e.getMessage());
        }
    }
}
