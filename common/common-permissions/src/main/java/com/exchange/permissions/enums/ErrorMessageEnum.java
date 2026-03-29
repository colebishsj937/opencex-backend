package com.exchange.permissions.enums;

import lombok.Getter;

/**
 * 错误消息枚举
 * 
 * @author Exchange
 */
@Getter
public enum ErrorMessageEnum {
    
    /**
     * 未登录或登录已过期
     */
    UNAUTHORIZED("未登录或登录已过期，请重新登录"),
    
    /**
     * 请求已超时
     */
    REQUEST_TIMEOUT("请求已超时，请重新发起请求"),
    
    /**
     * 签名验证失败
     */
    INVALID_SIGN("签名验证失败"),
    
    /**
     * MD5算法不可用
     */
    MD5_ALGORITHM_UNAVAILABLE("MD5算法不可用"),
    
    /**
     * 重复请求
     */
    DUPLICATE_REQUEST("重复请求，请稍后再试");
    
    private final String value;
    
    ErrorMessageEnum(String value) {
        this.value = value;
    }
}

