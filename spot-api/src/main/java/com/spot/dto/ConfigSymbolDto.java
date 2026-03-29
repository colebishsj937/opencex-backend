package com.spot.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ConfigSymbolDto {
    private BigDecimal limitVolumeMin;
    private BigDecimal limitPriceMin;
    private String symbol;
    private String showName;
    private BigDecimal marketBuyMin;
    private Integer multiple;
    private Byte isOnlyHoldShow;
    private BigDecimal marketSellMin;
    private Integer sort;
    private BigDecimal quoteFeeRate;
    private Integer volume;
    private String depth;
    private Integer price;
    private String IsMine;
    private String name;
    private String IsLimitPlat;
    private Integer showPrecision;
    private String longName;
}
