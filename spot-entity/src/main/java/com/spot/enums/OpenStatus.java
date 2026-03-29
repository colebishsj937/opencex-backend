package com.spot.enums;

import lombok.Getter;

/**
 * 开放状态枚举
 * 用于充值、提现等功能的开关状态
 */
@Getter
public enum OpenStatus {
    
    /**
     * 0 - 关闭
     */
    CLOSED(0, "关闭"),
    
    /**
     * 1 - 开启
     */
    OPEN(1, "开启");

    /**
     * 状态码（数据库存储值）
     */
    private final Integer code;

    /**
     * 状态描述
     */
    private final String description;

    OpenStatus(Integer code, String description) {
        this.code = code;
        this.description = description;
    }

    /**
     * 根据状态码获取枚举
     */
    public static OpenStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (OpenStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知的开放状态码: " + code);
    }

    /**
     * 判断是否开启
     */
    public boolean isOpen() {
        return this == OPEN;
    }

    /**
     * 判断是否关闭
     */
    public boolean isClosed() {
        return this == CLOSED;
    }

    @Override
    public String toString() {
        return String.format("%s(%d)", description, code);
    }
}
