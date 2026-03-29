package com.spot.model.binance;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 24小时行情消息
 * 
 * @author system
 * @date 2026-01-28
 */
public class TickerMessage extends StreamMessage {
    
    /**
     * 24小时价格变化
     */
    @JsonProperty("p")
    private String priceChange;
    
    /**
     * 24小时价格变化百分比
     */
    @JsonProperty("P")
    private String priceChangePercent;
    
    /**
     * 加权平均价
     */
    @JsonProperty("w")
    private String weightedAvgPrice;
    
    /**
     * 前一天的收盘价
     */
    @JsonProperty("x")
    private String prevClosePrice;
    
    /**
     * 最新价
     */
    @JsonProperty("c")
    private String currentPrice;
    
    /**
     * 最新成交量
     */
    @JsonProperty("Q")
    private String currentQuantity;
    
    /**
     * 最高买单价
     */
    @JsonProperty("b")
    private String bestBidPrice;
    
    /**
     * 最高买单数量
     */
    @JsonProperty("B")
    private String bestBidQuantity;
    
    /**
     * 最低卖单价
     */
    @JsonProperty("a")
    private String bestAskPrice;
    
    /**
     * 最低卖单数量
     */
    @JsonProperty("A")
    private String bestAskQuantity;
    
    /**
     * 开盘价
     */
    @JsonProperty("o")
    private String openPrice;
    
    /**
     * 最高价
     */
    @JsonProperty("h")
    private String highPrice;
    
    /**
     * 最低价
     */
    @JsonProperty("l")
    private String lowPrice;
    
    /**
     * 成交量
     */
    @JsonProperty("v")
    private String volume;
    
    /**
     * 成交额
     */
    @JsonProperty("q")
    private String quoteVolume;
    
    /**
     * 统计开始时间
     */
    @JsonProperty("O")
    private Long openTime;
    
    /**
     * 统计结束时间
     */
    @JsonProperty("C")
    private Long closeTime;
    
    /**
     * 第一笔交易ID
     */
    @JsonProperty("F")
    private Long firstTradeId;
    
    /**
     * 最后一笔交易ID
     */
    @JsonProperty("L")
    private Long lastTradeId;
    
    /**
     * 交易笔数
     */
    @JsonProperty("n")
    private Long tradeCount;

    public String getPriceChange() {
        return priceChange;
    }

    public void setPriceChange(String priceChange) {
        this.priceChange = priceChange;
    }

    public String getPriceChangePercent() {
        return priceChangePercent;
    }

    public void setPriceChangePercent(String priceChangePercent) {
        this.priceChangePercent = priceChangePercent;
    }

    public String getWeightedAvgPrice() {
        return weightedAvgPrice;
    }

    public void setWeightedAvgPrice(String weightedAvgPrice) {
        this.weightedAvgPrice = weightedAvgPrice;
    }

    public String getPrevClosePrice() {
        return prevClosePrice;
    }

    public void setPrevClosePrice(String prevClosePrice) {
        this.prevClosePrice = prevClosePrice;
    }

    public String getCurrentPrice() {
        return currentPrice;
    }

    public void setCurrentPrice(String currentPrice) {
        this.currentPrice = currentPrice;
    }

    public String getCurrentQuantity() {
        return currentQuantity;
    }

    public void setCurrentQuantity(String currentQuantity) {
        this.currentQuantity = currentQuantity;
    }

    public String getBestBidPrice() {
        return bestBidPrice;
    }

    public void setBestBidPrice(String bestBidPrice) {
        this.bestBidPrice = bestBidPrice;
    }

    public String getBestBidQuantity() {
        return bestBidQuantity;
    }

    public void setBestBidQuantity(String bestBidQuantity) {
        this.bestBidQuantity = bestBidQuantity;
    }

    public String getBestAskPrice() {
        return bestAskPrice;
    }

    public void setBestAskPrice(String bestAskPrice) {
        this.bestAskPrice = bestAskPrice;
    }

    public String getBestAskQuantity() {
        return bestAskQuantity;
    }

    public void setBestAskQuantity(String bestAskQuantity) {
        this.bestAskQuantity = bestAskQuantity;
    }

    public String getOpenPrice() {
        return openPrice;
    }

    public void setOpenPrice(String openPrice) {
        this.openPrice = openPrice;
    }

    public String getHighPrice() {
        return highPrice;
    }

    public void setHighPrice(String highPrice) {
        this.highPrice = highPrice;
    }

    public String getLowPrice() {
        return lowPrice;
    }

    public void setLowPrice(String lowPrice) {
        this.lowPrice = lowPrice;
    }

    public String getVolume() {
        return volume;
    }

    public void setVolume(String volume) {
        this.volume = volume;
    }

    public String getQuoteVolume() {
        return quoteVolume;
    }

    public void setQuoteVolume(String quoteVolume) {
        this.quoteVolume = quoteVolume;
    }

    public Long getOpenTime() {
        return openTime;
    }

    public void setOpenTime(Long openTime) {
        this.openTime = openTime;
    }

    public Long getCloseTime() {
        return closeTime;
    }

    public void setCloseTime(Long closeTime) {
        this.closeTime = closeTime;
    }

    public Long getFirstTradeId() {
        return firstTradeId;
    }

    public void setFirstTradeId(Long firstTradeId) {
        this.firstTradeId = firstTradeId;
    }

    public Long getLastTradeId() {
        return lastTradeId;
    }

    public void setLastTradeId(Long lastTradeId) {
        this.lastTradeId = lastTradeId;
    }

    public Long getTradeCount() {
        return tradeCount;
    }

    public void setTradeCount(Long tradeCount) {
        this.tradeCount = tradeCount;
    }
}
