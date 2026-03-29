package com.spot.resp;

import com.spot.entity.MainnetCoin;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 提币网络响应
 */
@Data
public class WithdrawMainnetResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 币种符号
     */
    private String coinSymbol;

    /**
     * 支持提币的网络列表（mainnet_coin 表数据）
     */
    private List<MainnetCoin> mainnetList;

}
