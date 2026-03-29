package com.spot.model;

/**
 * MQ消息
 * 
 * @author system
 * @date 2026-01-28
 */
public class MqMessage {
    
    /**
     * 币对，如 BTCUSDT
     */
    private String symbol;
    
    /**
     * 数据类型：trade|kline_1m|depth|ticker
     */
    private String data_type;
    
    /**
     * 消息内容
     */
    private Object message;
    
    /**
     * 时间戳（13位）
     */
    private Long timestamp;
    
    /**
     * 检查消息是否过期（超过60秒）
     */
    public boolean isExpired() {
        if (timestamp == null) {
            return false;
        }
        long now = System.currentTimeMillis();
        return now - timestamp > 60000;
    }

    public String getSymbol() {
        return symbol;
    }

    public void setSymbol(String symbol) {
        this.symbol = symbol;
    }

    public String getData_type() {
        return data_type;
    }

    public void setData_type(String data_type) {
        this.data_type = data_type;
    }

    public Object getMessage() {
        return message;
    }

    public void setMessage(Object message) {
        this.message = message;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }
}
