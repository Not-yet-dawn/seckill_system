package com.wsj.seckill.payment.controller;

import com.wsj.seckill.common.dubbo.PaymentService;
import com.wsj.seckill.common.response.ResponseResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 支付服务控制器
 */
@RestController
@RequestMapping("/payment")
public class PaymentController {

    @Autowired
    private PaymentService paymentService;

    /**
     * 确认支付接口
     * @param orderNo 订单号
     * @return 支付结果
     */
    @PostMapping("/confirm")
    public ResponseResult<String> confirm(@RequestParam String orderNo) {
        return paymentService.confirmPayment(orderNo);
    }
}
