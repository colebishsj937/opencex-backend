package com.user.enums;

/**
 * 客户端类型枚举
 */
public enum ClientType {
    APP("app", "移动端"),
    WEB("web", "网页端"),
    PC("pc", "PC端");

    private final String code;
    private final String desc;

    ClientType(String code, String desc) {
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

