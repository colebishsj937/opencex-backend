package com.spot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 币安 WebSocket 配置
 * 
 * @author system
 * @date 2026-01-28
 */
@Data
@Component
@ConfigurationProperties(prefix = "binance.websocket")
public class BinanceWebSocketConfig {
    
    /**
     * 币安 WebSocket URL
     */
    private String url = "wss://stream.binance.com:443/ws";
    
    /**
     * 最大重试次数
     */
    private int maxRetries = 5;
    
    /**
     * 重试间隔(秒)
     */
    private int retryInterval = 5;
    
    /**
     * 最大退避时间(秒)
     */
    private int maxBackoff = 300;
    
    /**
     * 连接超时(秒)
     */
    private int connectionTimeout = 30;
    
    /**
     * 读取超时(秒)
     */
    private int readTimeout = 60;
    
    /**
     * 写入超时(秒)
     */
    private int writeTimeout = 10;
}

