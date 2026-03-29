package com.user.enums;

/**
 * 验证类型枚举
 */
public enum CheckType {
    GOOGLE("1", "谷歌验证"),
    MOBILE("2", "手机验证"),
    EMAIL("3", "邮箱验证");

    private final String code;
    private final String desc;

    CheckType(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }
}

