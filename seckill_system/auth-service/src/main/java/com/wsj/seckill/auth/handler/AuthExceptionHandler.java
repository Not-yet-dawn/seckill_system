package com.wsj.seckill.auth.handler;

import com.wsj.seckill.common.dto.ResultDTO;
import io.jsonwebtoken.JwtException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * @RestControllerAdvice, 处理 JWT 异常 (Token 过期/无效), 返回 ResultDTO (code=401, msg="Unauthorized")
 */
@RestControllerAdvice
public class AuthExceptionHandler {
    
    /**
     * 处理 JWT 异常
     */
    @ExceptionHandler(JwtException.class)
    public ResultDTO<String> handleJwtException(JwtException e) {
        return ResultDTO.<String>builder()
                .code(401)
                .msg("Unauthorized: " + e.getMessage())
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