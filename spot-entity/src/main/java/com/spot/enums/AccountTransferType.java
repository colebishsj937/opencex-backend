package com.spot.enums;

import lombok.Getter;

/**
 * 账户划转类型枚举
 */
@Getter
public enum AccountTransferType {
    
    /**
     * 现货账户转合约账户
     */
    WALLET_TO_CONTRACT("WALLET_TO_CONTRACT", "wallet_to_contract", "现货转合约"),
    
    /**
     * 合约账户转现货账户
     */
    CONTRACT_TO_WALLET("CONTRACT_TO_WALLET", "contract_to_wallet", "合约转现货");

    /**
     * 请求类型（大写）
     */
    private final String requestType;
    
    /**
     * Futures API 类型（小写）
     */
    private final String futuresType;
    
    /**
     * 描述
     */
    private final String description;

    AccountTransferType(String requestType, String futuresType, String description) {
        this.requestType = requestType;
        this.futuresType = futuresType;
        this.description = description;
    }

    /**
     * 根据请求类型获取枚举
     */
    public static AccountTransferType fromRequestType(String requestType) {
        if (requestType == null) {
            return null;
        }
        for (AccountTransferType type : values()) {
            if (type.requestType.equalsIgnoreCase(requestType)) {
                return type;
            }
        }
        return null;
    }

    /**
     * 根据 Futures API 类型获取枚举
     */
    public static AccountTransferType fromFuturesType(String futuresType) {
        if (futuresType == null) {
            return null;
        }
        for (AccountTransferType type : values()) {
            if (type.futuresType.equalsIgnoreCase(futuresType)) {
                return type;
            }
        }
        return null;
    }
}
