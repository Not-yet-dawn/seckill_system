package com.wsj.seckill.common.response;

/**
 * 响应结果工具类
 */
public class ResponseResultUtil {
    
    /**
     * 返回成功结果
     * @param data 数据
     * @param <T> 数据类型
     * @return 响应结果
     */
    public static <T> ResponseResult<T> success(T data) {
        return ResponseResult.success(data);
    }
    
    /**
     * 返回成功结果（无数据）
     * @param <T> 数据类型
     * @return 响应结果
     */
    public static <T> ResponseResult<T> success() {
        return ResponseResult.success();
    }
    
    /**
     * 返回错误结果
     * @param msg 错误信息
     * @param <T> 数据类型
     * @return 响应结果
     */
    public static <T> ResponseResult<T> error(String msg) {
        return ResponseResult.fail(500, msg);
    }
    
    /**
     * 返回自定义错误结果
     * @param code 错误码
     * @param msg 错误信息
     * @param <T> 数据类型
     * @return 响应结果
     */
    public static <T> ResponseResult<T> error(Integer code, String msg) {
        return ResponseResult.fail(code, msg);
    }
}