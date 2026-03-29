package com.spot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spot.model.BaseMessage;
import com.spot.model.ClientSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 消息处理服务
 * 
 * @author system
 * @date 2026-01-28
 */
@Service
public class MessageHandlerService {
    
    private static final Logger log = LoggerFactory.getLogger(MessageHandlerService.class);
    
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final DataQueryService dataQueryService;
    
    public MessageHandlerService(StringRedisTemplate redisTemplate,
                                DataQueryService dataQueryService) {
        this.redisTemplate = redisTemplate;
        this.dataQueryService = dataQueryService;
        this.objectMapper = new ObjectMapper();
    }
    
    /**
     * 处理消息
     */
    public void handleMessage(ClientSession clientSession, BaseMessage message) {
        try {
            String action = message.getEvent();
            
            // 处理心跳
            if (action == null && message.getPong() != null) {
                clientSession.setLastPongTime(LocalDateTime.now());
                return;
            }
            
            // 处理订阅
            if ("sub".equals(action) || "sub_batch".equals(action)) {
                handleSubscribe(clientSession, message);
            }
            // 处理取消订阅
            else if ("unsub".equals(action) || "unsub_batch".equals(action)) {
                handleUnsubscribe(clientSession, message);
            }
            // 处理请求
            else if ("req".equals(action)) {
                handleRequest(clientSession, message);
            }
            
        } catch (Exception e) {
            log.error("处理消息失败: clientId={}", clientSession.getId(), e);
        }
    }
    
    /**
     * 处理订阅
     */
    private void handleSubscribe(ClientSession clientSession, BaseMessage message) {
        String channel = message.getChannel();
        if (channel == null) {
            return;
        }
        
        // 支持批量订阅
        List<String> channels = Arrays.asList(channel.split(","));
        
        for (String ch : channels) {
            ch = ch.trim().toLowerCase();
            
            ClientSession.SubscribeData subscribeData = new ClientSession.SubscribeData();
            subscribeData.setAction("sub");
            subscribeData.setParams(buildSubscribeParams(message, ch));
            subscribeData.setFlutter(clientSession.isFlutter());
            
            clientSession.getSubscriptions().put(ch, subscribeData);
            log.debug("客户端订阅: clientId={}, channel={}", clientSession.getId(), ch);
        }
    }
    
    /**
     * 处理取消订阅
     */
    private void handleUnsubscribe(ClientSession clientSession, BaseMessage message) {
        String channel = message.getChannel();
        if (channel == null) {
            return;
        }
        
        // 支持批量取消订阅
        List<String> channels = Arrays.asList(channel.split(","));
        
        for (String ch : channels) {
            ch = ch.trim().toLowerCase();
            clientSession.getSubscriptions().remove(ch);
            log.debug("客户端取消订阅: clientId={}, channel={}", clientSession.getId(), ch);
        }
    }
    
    /**
     * 处理请求
     */
    private void handleRequest(ClientSession clientSession, BaseMessage message) {
        String channel = message.getChannel();
        if (channel == null) {
            return;
        }
        
        // 支持批量请求
        List<String> channels = Arrays.asList(channel.split(","));
        
        for (String ch : channels) {
            ch = ch.trim().toLowerCase();
            
            // 查询数据
            Map<String, Object> responseData = dataQueryService.queryData(ch, message, clientSession.isFlutter());
            
            if (responseData != null) {
                try {
                    String json = objectMapper.writeValueAsString(responseData);
                    // 使用高优先级队列发送
                    clientSession.getReqQueue().offer(json);
                } catch (Exception e) {
                    log.error("处理请求失败: clientId={}, channel={}", clientSession.getId(), ch, e);
                }
            }
        }
    }
    
    /**
     * 构建订阅参数
     */
    private Map<String, Object> buildSubscribeParams(BaseMessage message, String channel) {
        Map<String, Object> params = new HashMap<>();
        if (message.getParams() != null) {
            message.getParams().forEach((key, value) -> {
                if ("channel".equals(key)) {
                    params.put(key, channel);
                } else if ("cb_id".equals(key)) {
                    String cbId = value != null ? value.toString() : "1";
                    if (!"1".equals(cbId)) {
                        params.put(key, value);
                    } else {
                        // 从channel中提取币种
                        String[] parts = channel.split("_");
                        if (parts.length > 1) {
                            params.put(key, parts[1]);
                        }
                    }
                } else {
                    params.put(key, value);
                }
            });
        }
        return params;
    }
}

