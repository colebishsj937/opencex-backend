package com.spot.dto;

import lombok.Data;

import java.util.List;

@Data
public class LanDto {
    private String defLan;
    private List<LanguageConfDto> lanList;
}
