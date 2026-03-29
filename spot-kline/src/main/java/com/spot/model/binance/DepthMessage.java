package com.spot.model.binance;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

/**
 * 深度消息
 * 
 * @author system
 * @date 2026-01-28
 */
public class DepthMessage extends StreamMessage {
    
    @JsonProperty("U")
    private Long firstUpdateId;
    
    /**
     * 从上次推送至今新增的最后一个 update Id
     */
    @JsonProperty("u")
    private Long endUpdateId;
    
    @JsonProperty("b")
    private List<List<String>> bids;
    
    @JsonProperty("a")
    private List<List<String>> asks;

    public Long getFirstUpdateId() {
        return firstUpdateId;
    }

    public void setFirstUpdateId(Long firstUpdateId) {
        this.firstUpdateId = firstUpdateId;
    }

    public Long getEndUpdateId() {
        return endUpdateId;
    }

    public void setEndUpdateId(Long endUpdateId) {
        this.endUpdateId = endUpdateId;
    }

    public List<List<String>> getBids() {
        return bids;
    }

    public void setBids(List<List<String>> bids) {
        this.bids = bids;
    }

    public List<List<String>> getAsks() {
        return asks;
    }

    public void setAsks(List<List<String>> asks) {
        this.asks = asks;
    }
}
