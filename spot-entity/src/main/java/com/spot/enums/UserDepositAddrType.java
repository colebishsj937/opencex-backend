package com.spot.enums;

import lombok.Getter;

/**
 * 用户充值地址类型枚举
 */
@Getter
public enum UserDepositAddrType {
    
    /**
     * 1 - 普通充值地址
     */
    NORMAL(1, "普通充值地址");

    /**
     * 类型码（数据库存储值）
     */
    private final Integer code;

    /**
     * 类型描述
     */
    private final String description;

    UserDepositAddrType(Integer code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 根据类型码获取枚举
     */
    public static UserDepositAddrType fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (UserDepositAddrType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知的用户充值地址类型码: " + code);
    }

    @Override
    public String toString() {
        return String.format("%s(%d)", description, code);
    }
}
