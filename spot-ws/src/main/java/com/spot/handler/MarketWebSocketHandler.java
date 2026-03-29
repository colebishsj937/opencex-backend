package com.spot.handler;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spot.manager.ClientSessionManager;
import com.spot.model.BaseMessage;
import com.spot.model.ClientSession;
import com.spot.service.MessageHandlerService;
import com.spot.service.MessageSenderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.Map;

/**
 * 市场数据 WebSocket 处理器
 * 
 * @author system
 * @date 2026-01-28
 */
@Component
public class MarketWebSocketHandler extends TextWebSocketHandler {
    
    private static final Logger log = LoggerFactory.getLogger(MarketWebSocketHandler.class);
    
    private final ClientSessionManager sessionManager;
    private final MessageHandlerService messageHandlerService;
    private final MessageSenderService messageSenderService;
    private final ObjectMapper objectMapper;
    
    public MarketWebSocketHandler(ClientSessionManager sessionManager,
                                  MessageHandlerService messageHandlerService,
                                  MessageSenderService messageSenderService) {
        this.sessionManager = sessionManager;
        this.messageHandlerService = messageHandlerService;
        this.messageSenderService = messageSenderService;
        this.objectMapper = new ObjectMapper();
    }
    
    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        // 解析连接参数
        Map<String, String> params = parseQueryParams(session);
        
        // 生成客户端ID
        String clientId = sessionManager.generateClientId();
        
        // 创建客户端会话
        ClientSession clientSession = new ClientSession(clientId, session);
        clientSession.setParameters(params);
        
        // 判断是否是Flutter客户端
        boolean isFlutter = "flutter".equals(params.get("platform"));
        clientSession.setFlutter(isFlutter);
        
        // 添加到会话管理器
        sessionManager.addSession(clientSession);
        
        // 启动消息发送器
        messageSenderService.startMessageSender(clientSession);
        
        // 启动心跳
        messageSenderService.startHeartbeat(clientSession);
        
        log.info("客户端连接成功: id={}, isFlutter={}, params={}", 
                clientId, isFlutter, params);
    }
    
    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) throws Exception {
        try {
            String payload = message.getPayload();
            BaseMessage baseMessage = objectMapper.readValue(payload, BaseMessage.class);
            
            // 获取客户端会话
            ClientSession clientSession = findClientSession(session);
            if (clientSession == null) {
                log.warn("未找到客户端会话: sessionId={}", session.getId());
                return;
            }
            
            // 处理消息
            messageHandlerService.handleMessage(clientSession, baseMessage);
            
        } catch (Exception e) {
            log.error("处理消息失败: sessionId={}, message={}", session.getId(), message.getPayload(), e);
        }
    }
    
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) throws Exception {
        ClientSession clientSession = findClientSession(session);
        if (clientSession != null) {
            log.info("客户端连接关闭: id={}, status={}", clientSession.getId(), status);
            
            // 停止消息发送器
            messageSenderService.stopMessageSender(clientSession);
            
            // 移除会话
            sessionManager.removeSession(clientSession.getId());
        }
    }
    
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) throws Exception {
        log.error("WebSocket传输错误: sessionId={}", session.getId(), exception);
        
        ClientSession clientSession = findClientSession(session);
        if (clientSession != null) {
            sessionManager.removeSession(clientSession.getId());
        }
    }
    
    /**
     * 解析查询参数
     */
    private Map<String, String> parseQueryParams(WebSocketSession session) {
        Map<String, String> params = new HashMap<>();
        String uri = session.getUri() != null ? session.getUri().toString() : "";
        
        try {
            UriComponentsBuilder.fromUriString(uri)
                    .build()
                    .getQueryParams()
                    .forEach((key, values) -> {
                        if (!values.isEmpty()) {
                            params.put(key, values.get(0));
                        }
                    });
        } catch (Exception e) {
            log.error("解析查询参数失败: uri={}", uri, e);
        }
        
        return params;
    }
    
    /**
     * 查找客户端会话
     */
    private ClientSession findClientSession(WebSocketSession session) {
        return sessionManager.getAllSessions().values().stream()
                .filter(cs -> cs.getSession().getId().equals(session.getId()))
                .findFirst()
                .orElse(null);
    }
}

