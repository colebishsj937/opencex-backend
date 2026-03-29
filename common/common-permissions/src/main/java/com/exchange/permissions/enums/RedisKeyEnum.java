package com.exchange.permissions.enums;

import lombok.Getter;

/**
 * Redis键枚举
 * 
 * @author Exchange
 */
@Getter
public enum RedisKeyEnum {
    
    /**
     * 用户活跃时间key
     */
    USER_ACTIVE_TIME("user_active_time"),
    
    /**
     * 用户Token前缀
     */
    USER_TOKEN_PREFIX("user_"),
    
    /**
     * 请求防抖前缀
     */
    REQUEST_DEBOUNCE_PREFIX("request_debounce:");
    
    private final String value;
    
    RedisKeyEnum(String value) {
        this.value = value;
    }
}

