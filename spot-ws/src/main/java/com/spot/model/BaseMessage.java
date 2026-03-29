package com.spot.model;

import java.util.Map;

/**
 * 基础消息
 * 
 * @author system
 * @date 2026-01-28
 */
public class BaseMessage {
    
    /**
     * 操作：sub|unsub|req|sub_batch|unsub_batch
     */
    private String event;
    
    /**
     * 参数
     */
    private Map<String, Object> params;
    
    /**
     * Pong响应
     */
    private Long pong;
    
    /**
     * 获取订阅频道
     */
    public String getChannel() {
        if (params != null && params.containsKey("channel")) {
            Object channel = params.get("channel");
            return channel != null ? channel.toString().toLowerCase() : null;
        }
        return null;
    }
    
    /**
     * 获取币种
     */
    public String getSymbol() {
        if (params != null && params.containsKey("cb_id")) {
            Object cbId = params.get("cb_id");
            return cbId != null ? cbId.toString().toLowerCase() : null;
        }
        return null;
    }

    public String getEvent() {
        return event;
    }

    public void setEvent(String event) {
        this.event = event;
    }

    public Map<String, Object> getParams() {
        return params;
    }

    public void setParams(Map<String, Object> params) {
        this.params = params;
    }

    public Long getPong() {
        return pong;
    }

    public void setPong(Long pong) {
        this.pong = pong;
    }
}
