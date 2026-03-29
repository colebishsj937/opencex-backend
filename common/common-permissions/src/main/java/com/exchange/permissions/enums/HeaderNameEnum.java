package com.exchange.permissions.enums;

import lombok.Getter;

/**
 * HTTP Header 名称枚举
 * 
 * @author Exchange
 */
@Getter
public enum HeaderNameEnum {
    
    /**
     * Token header名称
     */
    EXCHANGE_TOKEN("exchange-token"),
    
    /**
     * 客户端标识header名称
     */
    EXCHANGE_CLIENT("exchange-client"),
    
    /**
     * 语言header名称
     */
    EXCHANGE_LANGUAGE("exchange-language"),
    
    /**
     * 路径header名称
     */
    EXCHANGE_PATH("exchange-path"),
    
    /**
     * 请求时间header名称
     */
    REQUEST_TIME("request-time"),
    
    /**
     * 时区header名称
     */
    TIMEZONE("timezone"),
    
    /**
     * 签名header名称
     */
    SIGN("sign");
    
    private final String value;
    
    HeaderNameEnum(String value) {
        this.value = value;
    }
}

