package com.yupi.yuaiagent.common.model;

import lombok.Data;

import java.io.Serializable;

/**
 * 统一响应封装类
 */
@Data
public class BaseResponse<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private int code;

    private T data;

    private String message;

    public BaseResponse(int code, T data, String message) {
        this.code = code;
        this.data = data;
        this.message = message;
    }

    public BaseResponse(int code, String message) {
        this(code, null, message);
    }

    public BaseResponse(int code, T data) {
        this(code, data, "");
    }
}
