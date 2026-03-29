package com.user.enums;

/**
 * 用户状态枚举
 */
public enum UserStatus {
    NORMAL(0, "正常"),
    DELETED(1, "已注销");

    private final Integer code;
    private final String desc;

    UserStatus(Integer code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public Integer getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }
}

