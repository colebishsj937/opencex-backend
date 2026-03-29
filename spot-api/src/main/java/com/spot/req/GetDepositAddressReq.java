package com.spot.req;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import java.io.Serializable;

/**
 * 获取充值地址请求
 */
@Data
public class GetDepositAddressReq implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主网名称
     */
    @NotBlank(message = "主网不能为空")
    private String mainnet;

    /**
     * 币种符号
     */
    @NotBlank(message = "币种不能为空")
    private String symbol;
}
