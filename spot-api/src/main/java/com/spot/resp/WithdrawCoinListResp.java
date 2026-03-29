package com.spot.resp;

import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * 可提币币种列表响应
 */
@Data
public class WithdrawCoinListResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 可提币币种列表
     */
    private List<CoinInfo> coinList;

    /**
     * 币种信息
     */
    @Data
    public static class CoinInfo implements Serializable {
        private static final long serialVersionUID = 1L;

        /**
         * 币种符号
         */
        private String coinSymbol;

        /**
         * 币种名称
         */
        private String coinName;

        /**
         * 图标
         */
        private String icon;

        /**
         * 排序
         */
        private Integer sort;
    }
}
