package com.spot.manager;

import com.spot.model.ClientSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 客户端会话管理器
 * 
 * @author system
 * @date 2026-01-28
 */
@Component
public class ClientSessionManager {
    
    private static final Logger log = LoggerFactory.getLogger(ClientSessionManager.class);
    
    private final Map<String, ClientSession> sessions = new ConcurrentHashMap<>();
    private final AtomicLong clientCounter = new AtomicLong(0);
    
    /**
     * 添加会话
     */
    public void addSession(ClientSession session) {
        sessions.put(session.getId(), session);
        log.info("添加客户端会话: id={}, 当前连接数={}", session.getId(), sessions.size());
    }
    
    /**
     * 移除会话
     */
    public void removeSession(String sessionId) {
        ClientSession session = sessions.remove(sessionId);
        if (session != null) {
            log.info("移除客户端会话: id={}, 当前连接数={}", sessionId, sessions.size());
        }
    }
    
    /**
     * 获取会话
     */
    public ClientSession getSession(String sessionId) {
        return sessions.get(sessionId);
    }
    
    /**
     * 获取所有会话
     */
    public Map<String, ClientSession> getAllSessions() {
        return sessions;
    }
    
    /**
     * 获取会话数量
     */
    public int getSessionCount() {
        return sessions.size();
    }
    
    /**
     * 生成客户端ID
     */
    public String generateClientId() {
        long timestamp = System.currentTimeMillis();
        long counter = clientCounter.incrementAndGet();
        return "client_" + timestamp + "_" + counter;
    }
}

