package com.spot.model.binance;

/**
 * 订阅响应消息
 * 
 * @author system
 * @date 2026-01-28
 */
public class HandleResponse {
    
    /**
     * 请求ID
     */
    private Long id;
    
    /**
     * 结果
     */
    private Object result;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Object getResult() {
        return result;
    }

    public void setResult(Object result) {
        this.result = result;
    }
}
