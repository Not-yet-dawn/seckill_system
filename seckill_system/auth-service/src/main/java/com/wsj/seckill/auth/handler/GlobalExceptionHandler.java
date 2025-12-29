package com.wsj.seckill.auth.handler;

import com.wsj.seckill.common.dto.ResultDTO;
import com.wsj.seckill.common.exception.BusinessException;
import com.wsj.seckill.common.exception.SeckillException;
import com.alibaba.csp.sentinel.slots.block.BlockException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理器 - 移动到auth-service
 * @author wsj
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    
    /**
     * 处理业务异常
     */
    @ExceptionHandler(BusinessException.class)
    public ResultDTO<String> handleBusinessException(BusinessException e) {
        return ResultDTO.<String>builder()
                .code(e.getCode())
                .msg(e.getMessage())
                .build();
    }
    
    /**
     * 处理秒杀异常
     */
    @ExceptionHandler(SeckillException.class)
    public ResultDTO<String> handleSeckillException(SeckillException e) {
        return ResultDTO.<String>builder()
                .code(e.getCode())
                .msg(e.getMessage())
                .build();
    }
    
    /**
     * 处理 Sentinel 限流异常
     */
    @ExceptionHandler(BlockException.class)
    @ResponseStatus(HttpStatus.TOO_MANY_REQUESTS)
    public ResultDTO<String> handleBlockException(BlockException e) {
        return ResultDTO.<String>builder()
                .code(429)
                .msg("请求过于频繁，请稍后重试(Sentinel)")
                .build();
    }
    
    /**
     * 处理其他异常
     */
    @ExceptionHandler(Exception.class)
    public ResultDTO<String> handleException(Exception e) {
        return ResultDTO.<String>builder()
                .code(500)
                .msg("系统错误: " + e.getMessage())
                .build();
    }
}