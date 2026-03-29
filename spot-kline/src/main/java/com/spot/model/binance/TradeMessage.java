package com.spot.model.binance;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 逐笔交易消息
 * 
 * @author system
 * @date 2026-01-28
 */
public class TradeMessage extends StreamMessage {
    
    /**
     * 交易ID
     */
    @JsonProperty("t")
    private Long tradeId;
    
    /**
     * 成交价格
     */
    @JsonProperty("p")
    private String price;
    
    /**
     * 成交数量
     */
    @JsonProperty("q")
    private String quantity;
    
    /**
     * 成交时间
     */
    @JsonProperty("T")
    private Long tradeTime;
    
    /**
     * 买方是否是做市方
     * 如true，则此次成交是一个主动卖出单，否则是一个主动买入单
     */
    @JsonProperty("m")
    private Boolean isBuyerMaker;

    public Long getTradeId() {
        return tradeId;
    }

    public void setTradeId(Long tradeId) {
        this.tradeId = tradeId;
    }

    public String getPrice() {
        return price;
    }

    public void setPrice(String price) {
        this.price = price;
    }

    public String getQuantity() {
        return quantity;
    }

    public void setQuantity(String quantity) {
        this.quantity = quantity;
    }

    public Long getTradeTime() {
        return tradeTime;
    }

    public void setTradeTime(Long tradeTime) {
        this.tradeTime = tradeTime;
    }

    public Boolean getIsBuyerMaker() {
        return isBuyerMaker;
    }

    public void setIsBuyerMaker(Boolean isBuyerMaker) {
        this.isBuyerMaker = isBuyerMaker;
    }
}
