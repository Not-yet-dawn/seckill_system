package com.wsj.seckill.common.exception;

import lombok.Getter;
import lombok.Setter;

/**
 * 业务异常基类：extends RuntimeException, 用于幂等冲突、库存不足等
 */
@Getter
@Setter
public class BusinessException extends RuntimeException {
    private int code;

    public BusinessException(String message) {
        super(message);
    }

    public BusinessException(int code, String message) {
        super(message);
        this.code = code;
    }

    public BusinessException(String message, Throwable cause) {
        super(message, cause);
    }

    public BusinessException(int code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }
}