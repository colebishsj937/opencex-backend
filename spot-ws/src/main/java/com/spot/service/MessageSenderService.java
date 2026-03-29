package com.spot.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spot.model.ClientSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.concurrent.*;

/**
 * 消息发送服务
 * 
 * @author system
 * @date 2026-01-28
 */
@Service
public class MessageSenderService {
    
    private static final Logger log = LoggerFactory.getLogger(MessageSenderService.class);
    
    private final ObjectMapper objectMapper;
    private final ExecutorService executorService;
    private final ScheduledExecutorService scheduledExecutorService;
    private final Map<String, Future<?>> senderFutures = new ConcurrentHashMap<>();
    private final Map<String, ScheduledFuture<?>> heartbeatFutures = new ConcurrentHashMap<>();
    
    public MessageSenderService() {
        this.objectMapper = new ObjectMapper();
        this.executorService = Executors.newCachedThreadPool();
        this.scheduledExecutorService = Executors.newScheduledThreadPool(10);
    }
    
    /**
     * 启动消息发送器
     */
    public void startMessageSender(ClientSession clientSession) {
        Future<?> future = executorService.submit(() -> {
            while (!Thread.currentThread().isInterrupted()) {
                try {
                    // 优先处理req请求（高优先级）
                    String reqMsg = clientSession.getReqQueue().poll(100, TimeUnit.MILLISECONDS);
                    if (reqMsg != null) {
                        sendMessage(clientSession.getSession(), reqMsg);
                        continue;
                    }
                    
                    // 处理广播消息（低优先级）
                    String broadcastMsg = clientSession.getBroadcastQueue().poll(100, TimeUnit.MILLISECONDS);
                    if (broadcastMsg != null) {
                        sendMessage(clientSession.getSession(), broadcastMsg);
                    }
                    
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    log.error("消息发送失败: clientId={}", clientSession.getId(), e);
                }
            }
        });
        
        senderFutures.put(clientSession.getId(), future);
        log.debug("启动消息发送器: clientId={}", clientSession.getId());
    }
    
    /**
     * 停止消息发送器
     */
    public void stopMessageSender(ClientSession clientSession) {
        // 停止发送器
        Future<?> senderFuture = senderFutures.remove(clientSession.getId());
        if (senderFuture != null) {
            senderFuture.cancel(true);
        }
        
        // 停止心跳
        ScheduledFuture<?> heartbeatFuture = heartbeatFutures.remove(clientSession.getId());
        if (heartbeatFuture != null) {
            heartbeatFuture.cancel(true);
        }
        
        log.debug("停止消息发送器: clientId={}", clientSession.getId());
    }
    
    /**
     * 发送消息
     */
    private void sendMessage(WebSocketSession session, String message) {
        try {
            if (session.isOpen()) {
                session.sendMessage(new TextMessage(message));
            }
        } catch (Exception e) {
            log.error("发送消息失败: sessionId={}", session.getId(), e);
        }
    }
    
    /**
     * 启动心跳
     */
    public void startHeartbeat(ClientSession clientSession) {
        ScheduledFuture<?> future = scheduledExecutorService.scheduleAtFixedRate(() -> {
            try {
                // 检查最后Pong时间
                LocalDateTime lastPong = clientSession.getLastPongTime();
                long secondsSinceLastPong = ChronoUnit.SECONDS.between(lastPong, LocalDateTime.now());
                
                if (secondsSinceLastPong > 120) {
                    log.warn("客户端心跳超时，断开连接: clientId={}, lastPong={}", 
                            clientSession.getId(), lastPong);
                    clientSession.getSession().close();
                    return;
                }
                
                // 发送Ping消息
                long timestamp = System.currentTimeMillis();
                String pingMsg = "{\"ping\":" + timestamp + "}";
                clientSession.getReqQueue().offer(pingMsg);
                clientSession.setLastPingTime(LocalDateTime.now());
                
            } catch (Exception e) {
                log.error("心跳检测失败: clientId={}", clientSession.getId(), e);
            }
        }, 60, 60, TimeUnit.SECONDS);
        
        heartbeatFutures.put(clientSession.getId(), future);
        log.debug("启动心跳检测: clientId={}", clientSession.getId());
    }
}

