package com.wsj.seckill.common.dubbo;

import com.wsj.seckill.common.response.ResponseResult;

/**
 * 支付服务Dubbo接口
 */
public interface PaymentService {
    
    /**
     * 确认支付
     * @param orderNo 订单号
     * @return 支付结果
     */
    ResponseResult<String> confirmPayment(String orderNo);
}