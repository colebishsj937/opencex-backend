package com.spot.resp;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 充值网络响应
 */
@Data
public class DepositMainnetResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 币种符号
     */
    private String coinSymbol;

    /**
     * 支持充值的网络列表
     */
    private List<MainnetInfo> mainnetList;

    /**
     * 网络信息
     */
    @Data
    public static class MainnetInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        /**
         * 主网名称
         */
        private String mainnet;

        /**
         * 币种类型
         */
        private String coinType;

        /**
         * 合约地址
         */
        private String contractAddress;
    }
}
