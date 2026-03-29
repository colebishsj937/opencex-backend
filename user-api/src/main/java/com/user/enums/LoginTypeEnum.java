package com.user.enums;

/**
 * 登录方式枚举
 */
public enum LoginTypeEnum {
    
    /**
     * 手机号
     */
    PHONE(1, "手机号"),
    
    /**
     * 邮件
     */
    EMAIL(2, "邮件"),
    
    /**
     * 微信
     */
    WECHAT(3, "微信"),
    
    /**
     * QQ
     */
    QQ(4, "QQ");
    
    private final Integer value;
    private final String desc;
    
    LoginTypeEnum(Integer value, String desc) {
        this.value = value;
        this.desc = desc;
    }
    
    public Integer getValue() {
        return value;
    }
    
    public String getDesc() {
        return desc;
    }
    
    /**
     * 根据值获取枚举
     */
    public static LoginTypeEnum getByValue(Integer value) {
        if (value == null) {
            return null;
        }
        for (LoginTypeEnum type : LoginTypeEnum.values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        return null;
    }
}

