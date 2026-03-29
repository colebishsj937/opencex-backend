package com.user.enums;

public enum WhiteOperationType {
    ADD("200014","add","添加"),
    UPDATE("200015","update","修改"),
    DELETE("200016","delete","删除"),

    ;
    private final String value;
    private final String code;
    private final String desc;

    WhiteOperationType(String code, String value, String desc) {
        this.code = code;
        this.value = value;
        this.desc = desc;
    }

    public String getValue() {
        return value;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 根据value获取枚举
     */
    public static WhiteOperationType getByValue(String value) {
        if (value == null) {
            return null;
        }
        for (WhiteOperationType type : WhiteOperationType.values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        return null;
    }
}

