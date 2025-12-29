package com.wsj.seckill.order.enums;

/**
 * 响应码枚举
 */
public enum ResponseCodeEnum {
    /**
     * 成功
     */
    SUCCESS(200, "成功"),
    
    /**
     * 参数错误
     */
    PARAM_ERROR(400, "参数错误"),
    
    /**
     * 未授权
     */
    UNAUTHORIZED(401, "未授权"),
    
    /**
     * 禁止访问
     */
    FORBIDDEN(403, "禁止访问"),
    
    /**
     * 资源不存在
     */
    NOT_FOUND(404, "资源不存在"),
    
    /**
     * 请求过多
     */
    TOO_MANY_REQUESTS(429, "请求过多"),
    
    /**
     * 服务器内部错误
     */
    INTERNAL_SERVER_ERROR(500, "服务器内部错误"),
    
    /**
     * 服务不可用
     */
    SERVICE_UNAVAILABLE(503, "服务不可用"),
    
    /**
     * 秒杀活动未开始
     */
    SECKILL_NOT_STARTED(1001, "秒杀活动未开始"),
    
    /**
     * 秒杀活动已结束
     */
    SECKILL_ENDED(1002, "秒杀活动已结束"),
    
    /**
     * 库存不足
     */
    STOCK_INSUFFICIENT(1003, "库存不足"),
    
    /**
     * 超过限购数量
     */
    EXCEED_LIMIT(1004, "超过限购数量"),
    
    /**
     * 重复下单
     */
    DUPLICATE_ORDER(1005, "重复下单"),
    
    /**
     * 订单不存在
     */
    ORDER_NOT_EXIST(1006, "订单不存在"),
    
    /**
     * 系统错误
     */
    SYSTEM_ERROR(1007, "系统错误"),

    /**
     * 商品不存在
     */
    SKU_NOT_FOUND(1008, "商品不存在"),

    /**
     * 活动不存在或不匹配
     */
    ACTIVITY_NOT_FOUND(1009, "秒杀活动不匹配或已结束"),

    /**
     * 活动未开启
     */
    ACTIVITY_NOT_OPEN(1010, "秒杀活动未开启"),

    /**
     * 订单金额校验失败
     */
    ORDER_AMOUNT_ERROR(1011, "订单金额校验失败"),

    /**
     * 订单状态不正确
     */
    ORDER_STATUS_ERROR(1012, "当前订单状态不允许该操作");

    private final int code;
    private final String message;

    ResponseCodeEnum(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}