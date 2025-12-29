package com.wsj.seckill.common.exception;

/**
 * 秒杀特定异常：extends BusinessException, 用于超卖、活动未开始等
 */
public class SeckillException extends BusinessException {
    public SeckillException(String message) {
        super(message);
    }

    public SeckillException(int code, String message) {
        super(code, message);
    }

    public SeckillException(String message, Throwable cause) {
        super(message, cause);
    }

    public SeckillException(int code, String message, Throwable cause) {
        super(code, message, cause);
    }
}