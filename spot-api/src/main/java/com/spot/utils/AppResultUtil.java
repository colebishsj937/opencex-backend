package com.spot.utils;

import com.spot.resp.ApiResultVo;

/**
 * API结果工具类
 * 注意：多语言消息的替换由 MultiLanguageResponseInterceptor 拦截器处理
 */
public class AppResultUtil {

    /**
     * 成功响应
     */
    public static <T> ApiResultVo<T> success(T data) {
        return ApiResultVo.success(data);
    }

    /**
     * 成功响应（带消息）
     */
    public static <T> ApiResultVo<T> success(String message, T data) {
        return ApiResultVo.success(message, data);
    }

    /**
     * 失败响应
     */
    public static <T> ApiResultVo<T> fail(String message) {
        return ApiResultVo.fail(message);
    }

    /**
     * 失败响应（使用结果码和消息）
     */
    public static <T> ApiResultVo<T> fail(String code, String message) {
        return ApiResultVo.fail(code, message);
    }

    /**
     * 失败响应（使用结果码、消息和格式化参数）
     */
    public static <T> ApiResultVo<T> fail(String code, String message, java.util.List<Object> messageArgs) {
        return ApiResultVo.fail(code, message, messageArgs);
    }
}
