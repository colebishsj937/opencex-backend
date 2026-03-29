package com.exchange.permissions.enums;

import lombok.Getter;

/**
 * 响应字段名称枚举
 * 
 * @author Exchange
 */
@Getter
public enum ResponseFieldEnum {
    
    /**
     * 响应码字段
     */
    CODE("code"),
    
    /**
     * 响应消息字段
     */
    MESSAGE("message"),
    
    /**
     * 响应成功标识字段
     */
    SUCCESS("success"),
    
    /**
     * 响应数据字段
     */
    DATA("data");
    
    private final String value;
    
    ResponseFieldEnum(String value) {
        this.value = value;
    }
}

