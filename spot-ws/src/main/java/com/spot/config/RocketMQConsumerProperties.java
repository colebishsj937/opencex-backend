package com.spot.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * RocketMQ消费者配置属性
 */
@Component
@ConfigurationProperties(prefix = "rocketmq")
public class RocketMQConsumerProperties {
    
    /**
     * Socket消息配置
     */
    private TopicConfig socket = new TopicConfig();

    public TopicConfig getSocket() {
        return socket;
    }

    public void setSocket(TopicConfig socket) {
        this.socket = socket;
    }
    
    public static class TopicConfig {
        /**
         * 主题名称
         */
        private String topic;
        
        /**
         * 消费者组
         */
        private String group;

        public String getTopic() {
            return topic;
        }

        public void setTopic(String topic) {
            this.topic = topic;
        }

        public String getGroup() {
            return group;
        }

        public void setGroup(String group) {
            this.group = group;
        }
    }
}
