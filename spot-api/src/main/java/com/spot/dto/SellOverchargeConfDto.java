package com.spot.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class SellOverchargeConfDto {
    /**
     * 币对
     */
    private String symbol;
    /**
     * 加价比例 加价比例, 0.5表示加价 50%出售
     */
    private BigDecimal sellOverchargeRate;

    /**
     * 加价资产配比  0.6表明 正常资产40%, 另外60%需要加价卖出
     */
    private BigDecimal sellRisenAssetsRate;
    /**
     * 配置是否开启
     */
    private Integer isOpen;
    /**
     * 白名单
     */
    private String whiteList;

    /**
     * 撤单时间，单位 h
     */
    private Integer cancelLimitTime;
}
