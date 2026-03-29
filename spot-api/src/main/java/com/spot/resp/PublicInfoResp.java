package com.spot.resp;

import lombok.Data;

import java.io.Serializable;

@Data
public class PublicInfoResp implements Serializable {
    private Integer coAgentStatus;
    public String isStudio;
}
