package com.spot.resp;

import com.spot.dto.*;
import com.spot.entity.LanguageConf;
import lombok.Data;

import java.io.Serializable;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Data
public class PublicResp implements Serializable {
    private Map<String, ShowNameSymbolDto> coinList;
    private String depositOpen;
    private HashMap<String, Object> rate;
    private Integer otcOpen;
    private String maket_index;
    private LanDto lan;
    private List<String> klineScale;
    private Integer isNewContract;
    private Integer contractOpen;
    private Integer footer_style;
    private String mobileOpen;
    private List<LanguageConf> langList;
    private Map<String,Map<String, ConfigSymbolDto>> market;
    private String sharingPage;
    private Integer h5_mining_style;
}
