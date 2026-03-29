package com.spot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * WebSocket配置属性
 */
@Component
@ConfigurationProperties(prefix = "websocket")
public class WebSocketProperties {
    
    /**
     * 最大连接数
     */
    private int maxConnections = 10000;
    
    /**
     * 请求队列大小（高优先级）
     */
    private int reqQueueSize = 500;
    
    /**
     * 广播队列大小（低优先级）
     */
    private int broadcastQueueSize = 5000;
    
    /**
     * 心跳间隔（秒）
     */
    private int heartbeatInterval = 60;
    
    /**
     * 心跳超时（秒）
     */
    private int heartbeatTimeout = 120;

    public int getMaxConnections() {
        return maxConnections;
    }

    public void setMaxConnections(int maxConnections) {
        this.maxConnections = maxConnections;
    }

    public int getReqQueueSize() {
        return reqQueueSize;
    }

    public void setReqQueueSize(int reqQueueSize) {
        this.reqQueueSize = reqQueueSize;
    }

    public int getBroadcastQueueSize() {
        return broadcastQueueSize;
    }

    public void setBroadcastQueueSize(int broadcastQueueSize) {
        this.broadcastQueueSize = broadcastQueueSize;
    }

    public int getHeartbeatInterval() {
        return heartbeatInterval;
    }

    public void setHeartbeatInterval(int heartbeatInterval) {
        this.heartbeatInterval = heartbeatInterval;
    }

    public int getHeartbeatTimeout() {
        return heartbeatTimeout;
    }

    public void setHeartbeatTimeout(int heartbeatTimeout) {
        this.heartbeatTimeout = heartbeatTimeout;
    }
}
