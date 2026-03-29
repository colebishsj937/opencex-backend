package com.spot.enums;

/**
 * 订单状态枚举
 */
public enum OrderStatus {
    
    /**
     * 0 - 初始化状态，等待撮合
     */
    INIT(0, "init", "初始化"),
    
    /**
     * 1 - 新订单，已挂单等待撮合
     */
    NEW(1, "new", "新订单"),
    
    /**
     * 2 - 已完全成交
     */
    FILLED(2, "filled", "已成交"),
    
    /**
     * 3 - 部分成交
     */
    PART_FILLED(3, "part_filled", "部分成交"),
    
    /**
     * 4 - 已撤单
     */
    CANCELED(4, "canceled", "已撤单"),
    
    /**
     * 5 - 撤单中
     */
    PENDING_CANCEL(5, "pending_cancel", "撤单中"),
    
    /**
     * 6 - 已过期
     */
    EXPIRED(6, "expired", "已过期");

    /**
     * 状态码（数据库存储值）
     */
    private final Integer code;

    /**
     * 状态名称（英文）
     */
    private final String name;

    /**
     * 状态描述（中文）
     */
    private final String description;

    OrderStatus(Integer code, String name, String description) {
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
     * 根据状态码获取枚举
     */
    public static OrderStatus fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (OrderStatus status : values()) {
            if (status.code.equals(code)) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知的订单状态码: " + code);
    }

    /**
     * 根据名称获取枚举
     */
    public static OrderStatus fromName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return null;
        }
        for (OrderStatus status : values()) {
            if (status.name.equalsIgnoreCase(name.trim())) {
                return status;
            }
        }
        throw new IllegalArgumentException("未知的订单状态名称: " + name);
    }

    /**
     * 判断是否为活跃状态（可以参与撮合的状态）
     */
    public boolean isActive() {
        return this == NEW || this == PART_FILLED;
    }

    /**
     * 判断是否为排队状态（需要特殊处理的状态）
     */
    public boolean isQueue() {
        return this == INIT || this == PENDING_CANCEL;
    }

    /**
     * 判断是否为终结状态（不会再发生变化的状态）
     */
    public boolean isFinal() {
        return this == FILLED || this == CANCELED || this == EXPIRED;
    }

    /**
     * 判断是否可以撤单
     */
    public boolean isCancelable() {
        return this == NEW || this == PART_FILLED || this == INIT;
    }

    @Override
    public String toString() {
        return String.format("%s(%d)", description, code);
    }
}
