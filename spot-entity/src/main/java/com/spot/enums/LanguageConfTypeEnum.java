package com.spot.enums;

/**
 * 语言配置类型枚举
 */
public enum LanguageConfTypeEnum {
    
    /**
     * WEB
     */
    WEB(1, "WEB"),
    
    /**
     * APP
     */
    APP(2, "APP"),
    
    /**
     * 服务端
     */
    SERVER(3, "服务端"),
    
    /**
     * 管理后台
     */
    ADMIN(4, "管理后台");
    
    private final Integer value;
    private final String desc;
    
    LanguageConfTypeEnum(Integer value, String desc) {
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
    public static LanguageConfTypeEnum getByValue(Integer value) {
        if (value == null) {
            return null;
        }
        for (LanguageConfTypeEnum type : LanguageConfTypeEnum.values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        return null;
    }

    /**
     * 根据 exchangeClient 获取枚举
     * 
     * @param exchangeClient 客户端类型（如：app、web）
     * @return 对应的枚举，如果找不到则返回 APP
     */
    public static LanguageConfTypeEnum getByExchangeClient(String exchangeClient) {
        if (exchangeClient == null) {
            return APP; // 默认返回 APP
        }
        String client = exchangeClient.toLowerCase();
        if ("app".equals(client)) {
            return APP;
        } else if ("web".equals(client)) {
            return WEB;
        } else {
            return APP; // 默认返回 APP
        }
    }
}
