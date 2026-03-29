package com.spot.dto;

import lombok.Data;

@Data
public class ShowNameSymbolDto {
    private String showName;
    private String name;
    private String icon;
    private Integer sort;
    private Integer showPrecision;
    private Integer contractPrecision;
    private String depositOpen;
}
