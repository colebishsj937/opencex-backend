package com.spot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * RocketMQ配置属性
 */
@Data
@Component
@ConfigurationProperties(prefix = "rocketmq")
public class RocketMQProperties {
    
    /**
     * Socket消息配置
     */
    private TopicConfig socket = new TopicConfig();
    
    /**
     * Spot交易消息配置
     */
    private TopicConfig spot = new TopicConfig();
    
    @Data
    public static class TopicConfig {
        /**
         * 主题名称
         */
        private String topic;
        
        /**
         * 生产者组
         */
        private String group;
    }
}

