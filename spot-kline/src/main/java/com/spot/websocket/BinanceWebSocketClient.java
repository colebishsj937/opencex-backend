package com.spot.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.spot.model.binance.*;
import com.spot.service.DataProcessService;
import okhttp3.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import okio.ByteString;
import org.springframework.stereotype.Component;

import javax.annotation.PreDestroy;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 币安 WebSocket 客户端
 * 
 * @author system
 * @date 2026-01-28
 */
@Component
public class BinanceWebSocketClient {
    
    private static final Logger log = LoggerFactory.getLogger(BinanceWebSocketClient.class);
    
    private final OkHttpClient client;
    private final ObjectMapper objectMapper;
    private final DataProcessService dataProcessService;
    
    private WebSocket webSocket;
    private volatile boolean isRunning = false;
    
    public BinanceWebSocketClient(DataProcessService dataProcessService) {
        this.dataProcessService = dataProcessService;
        this.objectMapper = new ObjectMapper();
        this.client = new OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(10, TimeUnit.SECONDS)
                .pingInterval(20, TimeUnit.SECONDS)
                .build();
    }
    
    /**
     * 连接并订阅币种数据
     */
    public void connectAndSubscribe(String symbol) {
        String url = "wss://stream.binance.com:443/ws";
        
        Request request = new Request.Builder()
                .url(url)
                .build();
        
        webSocket = client.newWebSocket(request, new WebSocketListener() {
            @Override
            public void onOpen(WebSocket webSocket, Response response) {
                log.info("【WebSocket连接成功】symbol={}", symbol);
                isRunning = true;
                
                // 订阅消息
                log.info("【开始订阅】symbol={}", symbol);
                subscribe(webSocket, symbol);
                log.info("【订阅命令已发送】symbol={}, 等待币安响应和数据推送...", symbol);
            }
            
            @Override
            public void onMessage(WebSocket webSocket, String text) {
                // 增加详细日志
                log.info("【收到消息】symbol={}, 消息长度={}", symbol, text.length());
                log.info("【消息内容】{}", text.length() > 500 ? text.substring(0, 500) + "..." : text);
                
                try {
                    handleMessage(text, symbol);
                    log.info("【处理完成】symbol={}", symbol);
                } catch (Exception e) {
                    log.error("【处理失败】symbol={}, message={}", symbol, text, e);
                }
            }
            
            @Override
            public void onMessage(WebSocket webSocket, ByteString bytes) {
                onMessage(webSocket, bytes.utf8());
            }
            
            @Override
            public void onFailure(WebSocket webSocket, Throwable t, Response response) {
                log.error("WebSocket连接失败: symbol={}", symbol, t);
                isRunning = false;
                // 触发重连
                reconnect(symbol);
            }
            
            @Override
            public void onClosing(WebSocket webSocket, int code, String reason) {
                log.info("WebSocket连接关闭中: symbol={}, code={}, reason={}", symbol, code, reason);
                webSocket.close(1000, null);
                isRunning = false;
            }
            
            @Override
            public void onClosed(WebSocket webSocket, int code, String reason) {
                log.info("WebSocket连接已关闭: symbol={}, code={}, reason={}", symbol, code, reason);
                isRunning = false;
            }
        });
    }
    
    /**
     * 订阅币种数据流
     */
    private void subscribe(WebSocket webSocket, String symbol) {
        try {
            HandleRequest request = new HandleRequest();
            request.setMethod("SUBSCRIBE");
            request.setId(System.currentTimeMillis());
            request.setParams(getStreamSubscriptions(symbol));
            
            String json = objectMapper.writeValueAsString(request);
            log.info("发送订阅消息: {}", json);
            webSocket.send(json);
        } catch (Exception e) {
            log.error("发送订阅消息失败: symbol={}", symbol, e);
        }
    }
    
    /**
     * 获取订阅的数据流列表
     */
    private List<String> getStreamSubscriptions(String symbol) {
        return List.of(
            symbol + "@depth@1000ms",  // 增量深度信息
            symbol + "@trade",          // 逐笔交易
            symbol + "@ticker",         // 24小时Ticker
            symbol + "@kline_1m",       // K线 - 1分钟
            symbol + "@kline_3m",       // K线 - 3分钟
            symbol + "@kline_5m",       // K线 - 5分钟
            symbol + "@kline_15m",      // K线 - 15分钟
            symbol + "@kline_30m",      // K线 - 30分钟
            symbol + "@kline_1h",       // K线 - 1小时
            symbol + "@kline_2h",       // K线 - 2小时
            symbol + "@kline_4h",       // K线 - 4小时
            symbol + "@kline_6h",       // K线 - 6小时
            symbol + "@kline_8h",       // K线 - 8小时
            symbol + "@kline_12h",      // K线 - 12小时
            symbol + "@kline_1d",       // K线 - 1天
            symbol + "@kline_3d",       // K线 - 3天
            symbol + "@kline_1w",       // K线 - 1周
            symbol + "@kline_1M"        // K线 - 1月
        );
    }
    
    /**
     * 处理接收到的消息
     */
    private void handleMessage(String message, String symbol) {
        try {
            log.info("【开始处理消息】symbol={}, 消息内容前100字符: {}", symbol, 
                message.length() > 100 ? message.substring(0, 100) : message);
            
            // 检查是否为 Ping 消息
            if (message.contains("\"method\":\"ping\"")) {
                log.info("【检测到Ping消息】symbol={}", symbol);
                handlePing(message);
                return;
            }
            
            // 检查是否为订阅响应
            if (message.contains("\"id\":")) {
                HandleResponse response = objectMapper.readValue(message, HandleResponse.class);
                if (response.getId() != null) {
                    log.info("【订阅响应】symbol={}, response={}", symbol, message);
                    log.info("【订阅成功，等待数据推送】symbol={}", symbol);
                    return;
                }
            }
            
            // 解析事件类型
            StreamMessage streamMessage = objectMapper.readValue(message, StreamMessage.class);
            String eventType = streamMessage.getEvent();
            
            if (eventType == null) {
                log.warn("【无事件类型】忽略消息: {}", message.length() > 100 ? message.substring(0, 100) : message);
                return;
            }
            
            log.info("【识别事件类型】eventType={}, symbol={}", eventType, symbol);
            
            // 根据事件类型处理消息
            switch (eventType) {
                case "kline":
                    log.info("【处理K线消息】symbol={}", symbol);
                    KlineMessage klineMessage = objectMapper.readValue(message, KlineMessage.class);
                    dataProcessService.processKlineMessage(klineMessage, symbol);
                    break;
                case "trade":
                    log.info("【处理交易消息】symbol={}", symbol);
                    TradeMessage tradeMessage = objectMapper.readValue(message, TradeMessage.class);
                    dataProcessService.processTradeMessage(tradeMessage, symbol);
                    break;
                case "depthUpdate":
                    log.info("【处理深度消息】symbol={}", symbol);
                    DepthMessage depthMessage = objectMapper.readValue(message, DepthMessage.class);
                    dataProcessService.processDepthMessage(depthMessage, symbol);
                    break;
                case "24hrTicker":
                    log.info("【处理Ticker消息】symbol={}", symbol);
                    TickerMessage tickerMessage = objectMapper.readValue(message, TickerMessage.class);
                    dataProcessService.processTickerMessage(tickerMessage, symbol);
                    break;
                default:
                    log.warn("【未知事件类型】eventType={}, message={}", eventType, message);
            }
        } catch (Exception e) {
            log.error("【处理消息异常】symbol={}, message={}", symbol, message, e);
        }
    }
    
    /**
     * 处理 Ping 消息
     */
    private void handlePing(String message) {
        try {
            String pongMessage = message.replace("\"ping\"", "\"pong\"");
            if (webSocket != null) {
                webSocket.send(pongMessage);
            }
        } catch (Exception e) {
            log.error("响应Ping消息失败", e);
        }
    }
    
    /**
     * 重连
     */
    private void reconnect(String symbol) {
        log.info("准备重连: symbol={}", symbol);
        try {
            Thread.sleep(5000); // 等待5秒后重连
            if (!isRunning) {
                connectAndSubscribe(symbol);
            }
        } catch (Exception e) {
            log.error("重连失败: symbol={}", symbol, e);
        }
    }
    
    /**
     * 关闭连接
     */
    @PreDestroy
    public void close() {
        isRunning = false;
        if (webSocket != null) {
            webSocket.close(1000, "应用关闭");
        }
        client.dispatcher().executorService().shutdown();
        client.connectionPool().evictAll();
    }
    
    public boolean isRunning() {
        return isRunning;
    }
}

