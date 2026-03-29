package com.user.enums;

/**
 * 手机认证状态枚举
 */
public enum MobileAuthStatus {
    DISABLED(0, "未开启"),
    ENABLED(1, "开启");

    private final Integer code;
    private final String desc;

    MobileAuthStatus(Integer code, String desc) {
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

