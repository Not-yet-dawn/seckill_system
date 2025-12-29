package com.wsj.seckill.common.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResponseResult<T> implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer code;
    private String msg;
    private T data;

    public static <T> ResponseResult<T> success() {
        return success(null);
    }

    public static <T> ResponseResult<T> success(T data) {
        return ResponseResult.<T>builder()
                .code(200)
                .msg("操作成功")
                .data(data)
                .build();
    }

    public static <T> ResponseResult<T> fail(Integer code, String msg) {
        return ResponseResult.<T>builder()
                .code(code)
                .msg(msg)
                .build();
    }
}