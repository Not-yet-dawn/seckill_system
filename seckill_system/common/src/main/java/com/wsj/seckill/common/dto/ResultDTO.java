package com.wsj.seckill.common.dto;

import lombok.Builder;
import lombok.Data;
import java.io.Serializable;

/**
 * 通用响应结果封装类
 * 用于统一API接口的响应格式，包含状态码、消息和数据
 * @param <T> 响应数据的类型
 */
@Data
@Builder
public class ResultDTO<T> implements Serializable {
    private static final long serialVersionUID = 1L;
    
    /**
     * 响应状态码
     * 200：成功
     * 400：客户端错误
     * 500：服务器错误
     * 其他：自定义状态码
     */
    private int code;
    
    /**
     * 响应消息，用于描述操作结果或错误信息
     */
    private String msg;
    
    /**
     * 响应数据，泛型类型，可以是任意对象
     */
    private T data;
    
    /**
     * 创建成功响应结果
     * @param data 响应数据
     * @param <T> 响应数据类型
     * @return 包含数据的成功响应
     */
    public static <T> ResultDTO<T> success(T data) {
        return ResultDTO.<T>builder()
                .code(200)
                .msg("success")
                .data(data)
                .build();
    }
    
    /**
     * 创建无数据的成功响应结果
     * @param <T> 响应数据类型
     * @return 无数据的成功响应
     */
    public static <T> ResultDTO<T> success() {
        return success(null);
    }
    
    /**
     * 创建错误响应结果
     * @param code 错误状态码
     * @param msg 错误消息
     * @param <T> 响应数据类型
     * @return 错误响应
     */
    public static <T> ResultDTO<T> error(int code, String msg) {
        return ResultDTO.<T>builder()
                .code(code)
                .msg(msg)
                .build();
    }
    
    /**
     * 创建默认错误响应结果（状态码500）
     * @param msg 错误消息
     * @param <T> 响应数据类型
     * @return 错误响应
     */
    public static <T> ResultDTO<T> error(String msg) {
        return error(500, msg);
    }
}