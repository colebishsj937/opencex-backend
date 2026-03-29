package com.spot.dto;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 合约账户余额响应实体
 * 对应 futures-api 的 AccountAsset
 */
@Data
public class FuturesAccountAsset implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 币种符号
     */
    private String symbol;

    /**
     * 可用余额（hot_money）
     */
    private BigDecimal available;

    /**
     * 冻结余额（cold_money，逐仓）
     */
    private BigDecimal frozen;

    /**
     * 保证金余额（margin_money，全仓）
     */
    private BigDecimal margin;

    /**
     * 总余额（available + frozen + margin）
     */
    private BigDecimal total;
}
