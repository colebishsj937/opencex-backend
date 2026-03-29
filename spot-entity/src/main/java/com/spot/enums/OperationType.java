package com.spot.enums;

/**
 * 操作类型枚举
 */
public enum OperationType {
    
    /**
     * 邮箱登录
     */
    EmailLogin("1", "邮箱登录"),
    
    /**
     * 邮箱注册
     */
    RegistByEmail("2", "邮箱注册"),
    
    /**
     * 找回密码
     */
    FindPassword("3", "找回密码"),
    
    /**
     * 数字货币提现
     */
    CryptoWithdraw("17", "数字货币提现");

    private final String value;
    private final String desc;

    OperationType(String value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    public String getValue() {
        return value;
    }

    public String getDesc() {
        return desc;
    }

    public static OperationType getByValue(String value) {
        if (value == null) {
            return null;
        }
        for (OperationType type : values()) {
            if (type.getValue().equals(value)) {
                return type;
            }
        }
        return null;
    }
}
