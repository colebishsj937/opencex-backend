package com.spot.resp;

import com.spot.entity.ConfigCoinSymbol;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * 获取充值地址响应
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GetDepositAddressResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 充值确认数
     */
    private Integer depositConfirm;

    /**
     * 充值地址
     */
    private String addressStr;

    /**
     * 备注（Memo/Tag）
     */
    private String memo;

    /**
     * 地址二维码（Base64）
     */
    private String addressQrCode;

    /**
     * 币种配置信息
     */
    private ConfigCoinSymbol coinSymbol;
}
