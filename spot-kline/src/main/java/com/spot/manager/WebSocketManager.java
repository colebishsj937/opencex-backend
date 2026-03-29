package com.spot.manager;

import com.spot.service.DataProcessService;
import com.spot.service.SymbolService;
import com.spot.websocket.BinanceWebSocketClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * WebSocket 连接管理器
 * 
 * @author system
 * @date 2026-01-28
 */
@Component
public class WebSocketManager {
    
    private static final Logger log = LoggerFactory.getLogger(WebSocketManager.class);
    
    private final SymbolService symbolService;
    private final DataProcessService dataProcessService;
    private final ExecutorService executorService;
    private final Map<String, BinanceWebSocketClient> clientMap = new ConcurrentHashMap<>();
    
    public WebSocketManager(SymbolService symbolService, DataProcessService dataProcessService) {
        this.symbolService = symbolService;
        this.dataProcessService = dataProcessService;
        this.executorService = Executors.newCachedThreadPool();
    }
    
    /**
     * 启动时初始化所有币种的连接
     */
    @PostConstruct
    public void init() {
        log.info("开始初始化WebSocket连接...");
        refreshConnections();
    }
    
    /**
     * 定时刷新连接（每小时检查一次）
     */
    @Scheduled(fixedRate = 3600000)
    public void refreshConnections() {
        log.info("刷新WebSocket连接...");
        
        List<String> symbols = symbolService.getAllActiveSymbols();
        if (symbols.isEmpty()) {
            log.warn("没有找到需要监听的交易对");
            return;
        }
        
        log.info("找到 {} 个交易对需要监听", symbols.size());
        
        for (String symbol : symbols) {
            // 确保K线表存在
            symbolService.ensureKlineTableExists(symbol);
            
            // 如果该币种还没有连接，则创建新连接
            if (!clientMap.containsKey(symbol)) {
                startConnection(symbol);
            } else {
                // 检查现有连接是否正常
                BinanceWebSocketClient client = clientMap.get(symbol);
                if (!client.isRunning()) {
                    log.info("币种 {} 的连接已断开，重新连接", symbol);
                    clientMap.remove(symbol);
                    startConnection(symbol);
                }
            }
        }
    }
    
    /**
     * 启动单个币种的连接
     */
    private void startConnection(String symbol) {
        executorService.submit(() -> {
            try {
                log.info("为币种 {} 创建WebSocket连接", symbol);
                BinanceWebSocketClient client = new BinanceWebSocketClient(dataProcessService);
                clientMap.put(symbol, client);
                
                // 启动连接（带重试机制）
                connectWithRetry(client, symbol);
            } catch (Exception e) {
                log.error("为币种 {} 创建WebSocket连接失败", symbol, e);
            }
        });
    }
    
    /**
     * 带重试机制的连接
     */
    private void connectWithRetry(BinanceWebSocketClient client, String symbol) {
        int maxRetries = 5;
        int retryInterval = 5000; // 5秒
        int maxBackoff = 300000; // 5分钟
        int currentInterval = retryInterval;
        
        for (int i = 0; i < maxRetries; i++) {
            try {
                client.connectAndSubscribe(symbol);
                
                // 等待连接建立
                Thread.sleep(2000);
                
                if (client.isRunning()) {
                    log.info("币种 {} 的WebSocket连接建立成功", symbol);
                    return;
                }
            } catch (Exception e) {
                log.error("币种 {} 的WebSocket连接失败，尝试次数: {}/{}", symbol, i + 1, maxRetries, e);
            }
            
            // 指数退避
            try {
                Thread.sleep(currentInterval);
                currentInterval = Math.min((int)(currentInterval * 1.5), maxBackoff);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        
        log.error("币种 {} 的WebSocket连接失败，已达到最大重试次数", symbol);
    }
    
    /**
     * 获取活跃连接数
     */
    public int getActiveConnectionCount() {
        return (int) clientMap.values().stream()
                .filter(BinanceWebSocketClient::isRunning)
                .count();
    }
    
    /**
     * 获取总连接数
     */
    public int getTotalConnectionCount() {
        return clientMap.size();
    }
}

