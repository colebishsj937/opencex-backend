package com.spot.resp;

import com.spot.dto.AccountAssetDto;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

/**
 * 账户资产列表响应
 */
@Data
public class AccountListResp implements Serializable {

    /**
     * 资产列表
     */
    private List<AccountAssetDto> assetList;

    /**
     * 总金额（USDT计价）
     */
    private BigDecimal totalAmount;
}
