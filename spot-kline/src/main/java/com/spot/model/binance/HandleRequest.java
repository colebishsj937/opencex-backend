package com.spot.model.binance;

import java.util.List;

/**
 * 订阅请求消息
 * 
 * @author system
 * @date 2026-01-28
 */
public class HandleRequest {
    
    /**
     * 方法：SUBSCRIBE/UNSUBSCRIBE
     */
    private String method;
    
    /**
     * 请求ID
     */
    private Long id;
    
    /**
     * 订阅参数
     */
    private List<String> params;

    public String getMethod() {
        return method;
    }

    public void setMethod(String method) {
        this.method = method;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public List<String> getParams() {
        return params;
    }

    public void setParams(List<String> params) {
        this.params = params;
    }
}
