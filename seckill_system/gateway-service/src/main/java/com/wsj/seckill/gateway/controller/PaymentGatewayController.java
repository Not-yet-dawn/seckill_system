package com.wsj.seckill.gateway.controller;

import com.wsj.seckill.common.dubbo.PaymentService;
import com.wsj.seckill.common.response.ResponseResult;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.web.bind.annotation.*;

/**
 * 支付网关控制器：将前端支付请求转发到 PaymentService
 */
@RestController
@RequestMapping("/payment")
public class PaymentGatewayController {

    @DubboReference(check = false, timeout = 1000, retries = 0, loadbalance = "shortestresponse", connections = 20)
    private PaymentService paymentService;

    @PostMapping("/confirm/{orderNo}")
    public ResponseResult<String> confirmPayment(@PathVariable String orderNo) {
        return paymentService.confirmPayment(orderNo);
    }
}