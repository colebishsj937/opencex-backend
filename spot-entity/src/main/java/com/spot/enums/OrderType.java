package com.spot.enums;

/**
 * 订单类型枚举
 */
public enum OrderType {
    
    /**
     * 1 - 限价单
     */
    LIMIT(1, "limit", "限价单"),
    
    /**
     * 2 - 市价单
     */
    MARKET(2, "market", "市价单"),
    
    /**
     * 3 - 止损单
     */
    STOP(3, "stop", "止损单");

    /**
     * 类型码（数据库存储值）
     */
    private final Integer code;

    /**
     * 类型名称（英文）
     */
    private final String name;

    /**
     * 类型描述（中文）
     */
    private final String description;

    OrderType(Integer code, String name, String description) {
        this.code = code;
        this.name = name;
        this.description = description;
    }

    public Integer getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 根据类型码获取枚举
     */
    public static OrderType fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (OrderType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知的订单类型码: " + code);
    }

    /**
     * 根据名称获取枚举
     */
    public static OrderType fromName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        for (OrderType type : values()) {
            if (type.name.equalsIgnoreCase(name.trim())) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知的订单类型名称: " + name);
    }

    /**
     * 判断是否为市价单
     */
    public boolean isMarket() {
        return this == MARKET;
    }

    /**
     * 判断是否为限价单
     */
    public boolean isLimit() {
        return this == LIMIT;
    }

    @Override
    public String toString() {
        return String.format("%s(%d)", description, code);
    }
}
