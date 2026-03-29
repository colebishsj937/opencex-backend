package com.exchange.permissions.enums;

import lombok.Getter;

/**
 * 配置值枚举
 * 
 * @author Exchange
 */
@Getter
public enum ConfigValueEnum {
    
    /**
     * Token缓存过期时间（分钟）
     */
    TOKEN_CACHE_EXPIRE_MINUTES(30),
    
    /**
     * 用户活跃时间过期时间（小时）
     */
    ACTIVE_TIME_EXPIRE_HOURS(48),
    
    /**
     * 请求时间允许的最大偏差（毫秒）
     */
    REQUEST_TIME_MAX_DEVIATION_MS(10000),
    
    /**
     * 签名验证最低版本号
     */
    MIN_SIGN_VERSION(10),
    
    /**
     * 毫秒转秒的除数
     */
    MILLIS_TO_SECONDS(1000),
    
    /**
     * 16进制转换掩码
     */
    HEX_MASK(0xff);
    
    private final int intValue;
    private final long longValue;
    
    ConfigValueEnum(int value) {
        this.intValue = value;
        this.longValue = value;
    }
    
    ConfigValueEnum(long value) {
        this.intValue = (int) value;
        this.longValue = value;
    }
    
    public int getIntValue() {
        return intValue;
    }
    
    public long getLongValue() {
        return longValue;
    }
}

