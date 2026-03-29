package com.spot.resp;

import com.spot.dto.ConfigSymbolDto;
import lombok.Data;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Map;

@Data
public class MarketResp implements Serializable {

    private Map<String, Map<String, ConfigSymbolDto>> market;

    private long localPublicInfoTime;

    private String localPublicInfoTimeFormat;

    private Map<String, Object> rate;

    private Map<String, Object> coinList;

    private Map<String, Object> followCoinList;

    private ArrayList<String> marketSort;
}
