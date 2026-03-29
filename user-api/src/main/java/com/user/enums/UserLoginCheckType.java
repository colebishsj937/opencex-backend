package com.user.enums;

/**
 * 用户登录验证类型枚举
 */
public enum UserLoginCheckType {
    GOOGLE(1, "google"),
    PHONE(2, "phone"),
    EMAIL(3, "email");

    private final Integer code;
    private final String value;

    UserLoginCheckType(Integer code, String value) {
        this.code = code;
        this.value = value;
    }

    public Integer getCode() {
        return code;
    }

    public String getValue() {
        return value;
    }

    /**
     * 根据值获取枚举
     */
    public static UserLoginCheckType getByValue(Integer code) {
        if (code == null) {
            return null;
        }
        for (UserLoginCheckType type : UserLoginCheckType.values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}

