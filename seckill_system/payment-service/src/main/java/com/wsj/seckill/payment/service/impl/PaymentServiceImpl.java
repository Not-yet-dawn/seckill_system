package com.wsj.seckill.payment.service.impl;

import com.wsj.seckill.common.dubbo.PaymentService;
import com.wsj.seckill.common.response.ResponseResult;
import com.wsj.seckill.common.response.ResponseResultUtil;
import org.apache.dubbo.config.annotation.DubboService;
import com.wsj.seckill.common.dubbo.OrderService;
import com.wsj.seckill.common.dubbo.UserService;
import com.wsj.seckill.common.dto.OrderDTO;
import com.wsj.seckill.common.dto.UserDTO;
import com.wsj.seckill.common.enums.OrderStatusEnum;
import org.apache.dubbo.config.annotation.DubboReference;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import lombok.extern.slf4j.Slf4j;

import java.util.Random;

/**
 * 支付服务实现类
 * 简化版：用户符合资格即可完成支付
 */
@Slf4j
@DubboService(interfaceClass = com.wsj.seckill.common.dubbo.PaymentService.class)
@Service
public class PaymentServiceImpl implements PaymentService {

    @DubboReference(check = false, timeout = 3000, retries = 0, loadbalance = "shortestresponse", connections = 20)
    private OrderService orderService;
    
    @DubboReference(check = false, timeout = 3000, retries = 0, loadbalance = "shortestresponse", connections = 20)
    private UserService userService;

    @Autowired
    private RocketMQTemplate rocketMQTemplate;

    @Override
    public ResponseResult<String> confirmPayment(String orderNo) {
        if (log.isDebugEnabled()) {
            log.debug("收到支付确认请求，订单号: {}", orderNo);
        }

        // 1. 参数校验
        if (!StringUtils.hasText(orderNo)) {
            return ResponseResultUtil.error("订单号不能为空");
        }

        // 2. 根据 orderNo 查询订单状态
        OrderDTO orderDTO = orderService.queryOrderStatus(orderNo);
        if (orderDTO == null) {
            return ResponseResultUtil.error("订单不存在");
        }

        // 3. 检查订单状态
        if (orderDTO.getStatus() == null) {
            return ResponseResultUtil.error("订单状态异常");
        }
        // 使用 == 比较int类型，而不是equals()
        if (OrderStatusEnum.PENDING_PAYMENT.getCode() != orderDTO.getStatus()) {
            return ResponseResultUtil.error("订单状态不允许支付，当前状态: " + orderDTO.getStatus());
        }
        
        // 4. 检查用户资格
        try {
            // 将String类型的userId转换为Long
            Long userId = Long.parseLong(orderDTO.getUserId());
            UserDTO user = userService.getUserById(userId);
            if (user == null) {
                return ResponseResultUtil.error("用户信息不存在，无法完成支付");
            }
            
            // 简单资格检查：用户账户必须正常（未删除）
            if (user.getDeleted() != null && user.getDeleted() != 0) {
                return ResponseResultUtil.error("用户账户异常，无法完成支付");
            }
            
            // 模拟支付资格检查（可以添加更多业务规则）
            if (!checkUserEligibility(user, orderDTO)) {
                return ResponseResultUtil.error("用户不符合支付资格");
            }
            
        } catch (Exception e) {
            return ResponseResultUtil.error("用户资格检查失败: " + e.getMessage());
        }

        // 5. 模拟支付处理（简化版）
        try {
            // 移除硬编码的延迟，提高系统吞吐量
            
            // 发送支付成功消息到 RocketMQ
            // 通过消息队列异步更新订单状态，保证分布式环境下的一致性和解耦
            rocketMQTemplate.convertAndSend("payment-success-topic", orderNo);
            if (log.isDebugEnabled()) {
                log.debug("支付成功消息已发送，订单号: {}", orderNo);
            }
            
            return ResponseResultUtil.success("支付请求已受理，正在处理中");
        } catch (Exception e) {
            log.error("支付处理失败，订单号: {}", orderNo, e);
            return ResponseResultUtil.error("支付处理失败: " + e.getMessage());
        }
    }
    
    /**
     * 检查用户支付资格
     * @param user 用户信息
     * @param order 订单信息
     * @return 是否符合资格
     */
    private boolean checkUserEligibility(UserDTO user, OrderDTO order) {
        // 1. 检查用户是否被禁用
        if (user.getDeleted() != null && user.getDeleted() != 0) {
            log.warn("用户账户已禁用，无法支付，用户ID: {}", user.getId());
            return false;
        }
        
        // 2. 检查订单金额是否匹配（模拟）
        if (order.getAmount() == null || Long.parseLong(order.getAmount()) <= 0) {
            log.warn("订单金额异常，无法支付，订单号: {}", order.getOrderNo());
            return false;
        }

        // 这里可以根据业务需要添加更多校验，如风控检查、余额检查等
        return true;
    }
}