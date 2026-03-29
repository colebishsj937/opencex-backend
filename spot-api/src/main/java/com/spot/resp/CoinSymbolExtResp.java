package com.spot.resp;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 币种扩展信息响应
 */
@Data
public class CoinSymbolExtResp implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 币种ID
     */
    private Long coinId;

    /**
     * 币种名称 例如:BTC
     */
    private String coinSymbol;

    /**
     * 币种简称（已解析多语言）
     */
    private String shortName;

    /**
     * 币种全称（已解析多语言）
     */
    private String longName;

    /**
     * 总量(对应文档总供应量)
     */
    private String totalAmount;

    /**
     * 发行时间
     */
    private LocalDateTime publishTime;

    /**
     * 发行总量
     */
    private BigDecimal publishAmount;

    /**
     * 流通总量
     */
    private BigDecimal currencyAmount;

    /**
     * 官网地址
     */
    private String officialUrl;

    /**
     * 区块链查询地址
     */
    private String blockchainUrl;

    /**
     * 简介（已解析多语言）
     */
    private String introduction;

    /**
     * 市值
     */
    private BigDecimal marketValue;

    /**
     * 最高价
     */
    private BigDecimal highestPrice;

    /**
     * 最低价
     */
    private BigDecimal lowestPrice;

    /**
     * 区块链浏览器
     */
    private String blockchainBrowser;
}
