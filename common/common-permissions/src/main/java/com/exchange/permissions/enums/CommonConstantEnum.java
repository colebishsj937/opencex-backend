package com.exchange.permissions.enums;

import lombok.Getter;

/**
 * 通用常量枚举
 * 
 * @author Exchange
 */
@Getter
public enum CommonConstantEnum {
    
    /**
     * 用户信息在请求中的属性名
     */
    USER_ATTRIBUTE_NAME("user"),
    
    /**
     * JSON字段：用户ID
     */
    JSON_FIELD_ID("id"),
    
    /**
     * 响应Content-Type
     */
    CONTENT_TYPE_JSON("application/json;charset=UTF-8"),
    
    /**
     * 版本号前缀
     */
    VERSION_PREFIX("v"),
    
    /**
     * 路径分隔符
     */
    PATH_SEPARATOR("/"),
    
    /**
     * Redis键分隔符
     */
    REDIS_KEY_SEPARATOR(":"),
    
    /**
     * 签名字段分隔符
     */
    SIGN_FIELD_SEPARATOR(","),
    
    /**
     * MD5算法名称
     */
    MD5_ALGORITHM("MD5"),
    
    /**
     * 空字符串
     */
    EMPTY_STRING("");
    
    private final String value;
    
    CommonConstantEnum(String value) {
        this.value = value;
    }
}

