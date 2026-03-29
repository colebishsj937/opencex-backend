package com.spot.enums;

/**
 * 账户流水类型枚举
 */
public enum AccountRecordType {
    
    /**
     * 1 - 资金转入
     */
    TRANSFER_IN(1, "资金转入"),
    
    /**
     * 2 - 资金转出
     */
    TRANSFER_OUT(2, "资金转出"),
    
    /**
     * 3 - 下单
     */
    ORDER(3, "下单"),
    
    /**
     * 4 - 撤单
     */
    CANCEL(4, "撤单"),
    
    /**
     * 5 - 成交
     */
    TRADE(5, "成交"),
    
    /**
     * 6 - 提现申请
     */
    WITHDRAW_APPLY(6, "提现申请"),
    
    /**
     * 7 - 提现通过
     */
    WITHDRAW_PASS(7, "提现通过"),
    
    /**
     * 8 - 提现拒绝
     */
    WITHDRAW_REJECT(8, "提现拒绝"),
    
    /**
     * 9 - 充值
     */
    DEPOSIT(9, "充值"),
    
    /**
     * 10 - 内部充值
     */
    INTERNAL_DEPOSIT(10, "内部充值"),
    
    /**
     * 11 - 内部提现
     */
    INTERNAL_WITHDRAW(11, "内部提现"),
    
    /**
     * 12 - 手续费
     */
    FEE(12, "手续费"),
    
    /**
     * 13 - 解冻
     */
    UNFREEZE(13, "解冻");

    /**
     * 类型码（数据库存储值）
     */
    private final Integer code;

    /**
     * 类型描述（中文）
     */
    private final String description;

    AccountRecordType(Integer code, String description) {
        this.code = code;
        this.description = description;
    }

    public Integer getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    /**
     * 根据类型码获取枚举
     */
    public static AccountRecordType fromCode(Integer code) {
        if (code == null) {
            return null;
        }
        for (AccountRecordType type : values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        throw new IllegalArgumentException("未知的账户流水类型码: " + code);
    }

    @Override
    public String toString() {
        return String.format("%s(%d)", description, code);
    }
}
