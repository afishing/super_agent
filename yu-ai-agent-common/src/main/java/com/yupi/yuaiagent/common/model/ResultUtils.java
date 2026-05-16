package com.yupi.yuaiagent.common.model;

/**
 * 响应工具类
 */
public class ResultUtils {

    /**
     * 成功响应（带数据）
     */
    public static <T> BaseResponse<T> success(T data) {
        return new BaseResponse<>(0, data, "ok");
    }

    /**
     * 成功响应（无数据）
     */
    public static <T> BaseResponse<T> success() {
        return success(null);
    }

    /**
     * 失败响应
     */
    public static <T> BaseResponse<T> error(int code, String message) {
        return new BaseResponse<>(code, message);
    }

    /**
     * 失败响应（默认错误码）
     */
    public static <T> BaseResponse<T> error(String message) {
        return error(-1, message);
    }
}
