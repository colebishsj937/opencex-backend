package com.spot.resp;

import lombok.Data;
import java.io.Serializable;
import java.util.List;

/**
 * API统一响应结果
 * 注意：多语言消息的替换由 MultiLanguageResponseInterceptor 拦截器处理
 * 控制层只需返回 code，message 会由拦截器根据 code 自动从多语言缓存中获取并替换
 */
@Data
public class ApiResultVo<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 响应码
     */
    private String code;

    /**
     * 响应消息（由拦截器自动根据 code 从多语言缓存中获取并替换）
     */
    private String message;

    /**
     * 响应数据
     */
    private T data;

    /**
     * 消息格式化参数（用于替换多语言消息中的占位符，如 {0}, {1} 等）
     * 仅在需要格式化多语言消息时使用
     */
    private List<Object> messageArgs;

    public ApiResultVo() {
    }

    public ApiResultVo(String code, String message, T data) {
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public ApiResultVo(String code, String message, T data, List<Object> messageArgs) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.messageArgs = messageArgs;
    }

    public static <T> ApiResultVo<T> success(T data) {
        return new ApiResultVo<>("0", "", data);
    }

    public static <T> ApiResultVo<T> success(String message, T data) {
        return new ApiResultVo<>("0", message, data);
    }

    /**
     * 失败响应（传 code 和 message）
     * 如果传了 message，拦截器会用多语言消息覆盖；如果多语言缓存中没有，则使用传入的 message
     * 
     * @param code 错误码
     * @param message 错误消息（可选，拦截器会覆盖）
     * @return 失败响应
     */
    public static <T> ApiResultVo<T> fail(String code, String message) {
        return new ApiResultVo<>(code, message, null);
    }

    public static <T> ApiResultVo<T> fail(String code, String message, List<Object> messageArgs) {
        return new ApiResultVo<>(code, message, null, messageArgs);
    }
}
