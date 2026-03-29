package com.spot.req;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 合约划转请求参数
 * 用于调用 futures-api 的转账接口
 */
@Data
public class FuturesTransferReq implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 划转类型
     * wallet_to_contract: 币币到合约
     * contract_to_wallet: 合约到币币
     */
    private String transferType;

    /**
     * 币种符号
     */
    private String coinSymbol;

    /**
     * 业务id（用于幂等性，可选）
     */
    private String unionId;

    /**
     * 划转金额
     */
    private BigDecimal amount;
}
