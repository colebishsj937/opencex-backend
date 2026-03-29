package com.user.enums;

/**
 * 登录状态枚举
 */
public enum LoginStatus {
    LOCKED(0, "冻结"),
    NORMAL(1, "正常");

    private final Integer code;
    private final String desc;

    LoginStatus(Integer code, String desc) {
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

