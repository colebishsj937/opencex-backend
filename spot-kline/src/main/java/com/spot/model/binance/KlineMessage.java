package com.spot.model.binance;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * K线消息
 * 
 * @author system
 * @date 2026-01-28
 */
public class KlineMessage extends StreamMessage {
    
    /**
     * K线数据
     */
    @JsonProperty("k")
    private Kline kline;

    public Kline getKline() {
        return kline;
    }

    public void setKline(Kline kline) {
        this.kline = kline;
    }
    
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Kline {
        /**
         * 开始时间
         */
        @JsonProperty("t")
        private Long startTime;
        
        /**
         * 结束时间
         */
        @JsonProperty("T")
        private Long endTime;
        
        /**
         * 交易对
         */
        @JsonProperty("s")
        private String symbol;
        
        /**
         * 时间间隔
         */
        @JsonProperty("i")
        private String interval;
        
        /**
         * 第一个交易ID
         */
        @JsonProperty("f")
        private Long firstTradeId;
        
        /**
         * 最后一个交易ID
         */
        @JsonProperty("L")
        private Long lastTradeId;
        
        /**
         * 开盘价
         */
        @JsonProperty("o")
        private String open;
        
        /**
         * 收盘价
         */
        @JsonProperty("c")
        private String close;
        
        /**
         * 最高价
         */
        @JsonProperty("h")
        private String high;
        
        /**
         * 最低价
         */
        @JsonProperty("l")
        private String low;
        
        /**
         * 成交量
         */
        @JsonProperty("v")
        private String volume;
        
        /**
         * 交易数量
         */
        @JsonProperty("n")
        private Long numberOfTrades;
        
        /**
         * 是否完结
         */
        @JsonProperty("x")
        private Boolean isClosed;
        
        /**
         * 成交额
         */
        @JsonProperty("q")
        private String quoteAssetVolume;
        
        /**
         * 主动买入成交量
         */
        @JsonProperty("V")
        private String takerBuyBaseAssetVolume;
        
        /**
         * 主动买入成交额
         */
        @JsonProperty("Q")
        private String takerBuyQuoteAssetVolume;

        public Long getStartTime() {
            return startTime;
        }

        public void setStartTime(Long startTime) {
            this.startTime = startTime;
        }

        public Long getEndTime() {
            return endTime;
        }

        public void setEndTime(Long endTime) {
            this.endTime = endTime;
        }

        public String getSymbol() {
            return symbol;
        }

        public void setSymbol(String symbol) {
            this.symbol = symbol;
        }

        public String getInterval() {
            return interval;
        }

        public void setInterval(String interval) {
            this.interval = interval;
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

        public String getOpen() {
            return open;
        }

        public void setOpen(String open) {
            this.open = open;
        }

        public String getClose() {
            return close;
        }

        public void setClose(String close) {
            this.close = close;
        }

        public String getHigh() {
            return high;
        }

        public void setHigh(String high) {
            this.high = high;
        }

        public String getLow() {
            return low;
        }

        public void setLow(String low) {
            this.low = low;
        }

        public String getVolume() {
            return volume;
        }

        public void setVolume(String volume) {
            this.volume = volume;
        }

        public Long getNumberOfTrades() {
            return numberOfTrades;
        }

        public void setNumberOfTrades(Long numberOfTrades) {
            this.numberOfTrades = numberOfTrades;
        }

        public Boolean getIsClosed() {
            return isClosed;
        }

        public void setIsClosed(Boolean isClosed) {
            this.isClosed = isClosed;
        }

        public String getQuoteAssetVolume() {
            return quoteAssetVolume;
        }

        public void setQuoteAssetVolume(String quoteAssetVolume) {
            this.quoteAssetVolume = quoteAssetVolume;
        }

        public String getTakerBuyBaseAssetVolume() {
            return takerBuyBaseAssetVolume;
        }

        public void setTakerBuyBaseAssetVolume(String takerBuyBaseAssetVolume) {
            this.takerBuyBaseAssetVolume = takerBuyBaseAssetVolume;
        }

        public String getTakerBuyQuoteAssetVolume() {
            return takerBuyQuoteAssetVolume;
        }

        public void setTakerBuyQuoteAssetVolume(String takerBuyQuoteAssetVolume) {
            this.takerBuyQuoteAssetVolume = takerBuyQuoteAssetVolume;
        }
    }
}
