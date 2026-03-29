package com.spot.enums;

/**
 * 语言配置状态枚举
 */
public enum LanguageConfStatusEnum {
    
    /**
     * 关闭
     */
    CLOSED(0, "关闭"),
    
    /**
     * 开启
     */
    OPEN(1, "开启");
    
    private final Integer value;
    private final String desc;
    
    LanguageConfStatusEnum(Integer value, String desc) {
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
    public static LanguageConfStatusEnum getByValue(Integer value) {
        if (value == null) {
            return null;
        }
        for (LanguageConfStatusEnum status : LanguageConfStatusEnum.values()) {
            if (status.value.equals(value)) {
                return status;
            }
        }
        return null;
    }
}
