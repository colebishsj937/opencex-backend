package com.spot.enums;

import lombok.Getter;

/**
 * 用户充值地址状态枚举
 */
@Getter
public enum UserDepositAddrStatus {
    
    /**
     * 0 - 禁用
     */
    DISABLED(0, "禁用"),
    
    /**
     * 1 - 启用
     */
    ENABLED(1, "启用");

    /**
     * 状态码（数据库存储值）
     */
    private final Integer code;

    /**
     * 状态描述
     */
    private final String description;

    UserDepositAddrStatus(Integer code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 根据状态码获取枚举
     */
    public static UserDepositAddrStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (UserDepositAddrStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知的用户充值地址状态码: " + code);
    }

    @Override
    public String toString() {
        return String.format("%s(%d)", description, code);
    }
}
