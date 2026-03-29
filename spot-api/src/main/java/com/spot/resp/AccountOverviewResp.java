package com.spot.resp;

import com.spot.dto.AccountAssetDto;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 资产总览响应
 */
@Data
public class AccountOverviewResp implements Serializable {

    /**
     * 现货资产列表
     */
    private List<AccountAssetDto> spotAssetList;

    /**
     * 现货总金额（USDT计价）
     */
    private BigDecimal spotTotalAmount;

    /**
     * 合约资产列表
     */
    private List<AccountAssetDto> futuresAssetList;

    /**
     * 合约总金额（USDT计价）
     */
    private BigDecimal futuresTotalAmount;

    /**
     * 总资产金额（现货 + 合约，USDT计价）
     */
    private BigDecimal totalAmount;
}
