package com.spot.mq;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spot.model.MqMessage;
import com.spot.service.BroadcastService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * MQ消息消费者
 * 
 * @author system
 * @date 2026-01-28
 */
@Component
@RocketMQMessageListener(
    topic = "${rocketmq.socket.topic:SOCKET_TOPIC}",
    consumerGroup = "${rocketmq.socket.group:SOCKET_CONSUMER_GROUP}",
    maxReconsumeTimes = 3
)
public class MessageConsumer implements RocketMQListener<String> {
    
    private static final Logger log = LoggerFactory.getLogger(MessageConsumer.class);
    
    private final BroadcastService broadcastService;
    private final ObjectMapper objectMapper;
    
    public MessageConsumer(BroadcastService broadcastService) {
        this.broadcastService = broadcastService;
        this.objectMapper = new ObjectMapper();
    }
    
    @Override
    public void onMessage(String message) {
        try {
            // 解析MQ消息
            MqMessage mqMessage = objectMapper.readValue(message, MqMessage.class);
            
            // 检查消息是否过期
            if (mqMessage.isExpired()) {
                log.debug("消息已过期，丢弃: symbol={}, dataType={}, timestamp={}", 
                        mqMessage.getSymbol(), mqMessage.getData_type(), mqMessage.getTimestamp());
                return;
            }
            
            // 广播消息给订阅的客户端
            broadcastService.broadcastMessage(mqMessage);
            
        } catch (Exception e) {
            log.error("处理MQ消息失败: message={}", message, e);
        }
    }
}

