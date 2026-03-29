package com.spot.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 限流器 - 支持不同业务类型的限流
 * 
 * @author system
 * @date 2026-01-28
 */
public class RateLimiter {
    
    private static final Logger log = LoggerFactory.getLogger(RateLimiter.class);
    
    /**
     * 业务类型
     */
    public enum BusinessType {
        TRADE("trade"),        // 逐笔交易
        KLINE("kline"),        // K线
        DEPTH("depthUpdate"),  // 增量订单簿
        TICKER("24hrTicker");  // 行情数据
        
        private final String value;
        
        BusinessType(String value) {
            this.value = value;
        }
        
        public String getValue() {
            return value;
        }
    }
    
    /**
     * 限流数据
     */
    private final Map<String, SymbolLimit> data = new ConcurrentHashMap<>();
    
    /**
     * 限流配置（每秒最大数量）
     */
    private final Map<BusinessType, Integer> rateConfigs;
    
    /**
     * 构造函数
     */
    public RateLimiter(Map<BusinessType, Integer> rateConfigs) {
        this.rateConfigs = rateConfigs;
    }
    
    /**
     * 检查是否允许处理
     * 
     * @param businessType 业务类型
     * @param symbol 币种
     * @return true 允许，false 超过限制
     */
    public boolean allow(BusinessType businessType, String symbol) {
        Integer maxCount = rateConfigs.get(businessType);
        if (maxCount == null || maxCount <= 0) {
            // 未配置或配置为0表示不限流
            return true;
        }
        
        long now = System.currentTimeMillis() / 1000;
        symbol = symbol.toLowerCase();
        String key = businessType.getValue() + "_" + symbol;
        
        SymbolLimit limit = data.computeIfAbsent(key, k -> new SymbolLimit(now, 0, maxCount));
        
        synchronized (limit) {
            // 如果是同一秒，检查计数
            if (limit.getSecond() == now) {
                if (limit.getCount() >= limit.getMaxCount()) {
                    // 超过限制，不允许处理
                    return false;
                }
                // 增加计数
                limit.setCount(limit.getCount() + 1);
                return true;
            }
            
            // 新的秒，重置计数
            limit.setSecond(now);
            limit.setCount(1);
            return true;
        }
    }
    
    /**
     * 设置指定业务类型的限流配置
     */
    public void setRateLimit(BusinessType businessType, int maxCount) {
        rateConfigs.put(businessType, maxCount);
    }
    
    /**
     * 清理超过一定时间未使用的限流记录（避免内存泄漏）
     */
    public void cleanup() {
        long now = System.currentTimeMillis() / 1000;
        data.entrySet().removeIf(entry -> {
            SymbolLimit limit = entry.getValue();
            // 清理超过60秒未使用的记录
            return now - limit.getSecond() > 60;
        });
    }
    
    /**
     * 币种限流信息
     */
    private static class SymbolLimit {
        /**
         * 当前秒的时间戳
         */
        private long second;
        
        /**
         * 当前秒内的计数
         */
        private int count;
        
        /**
         * 最大允许数量
         */
        private int maxCount;
        
        public SymbolLimit(long second, int count, int maxCount) {
            this.second = second;
            this.count = count;
            this.maxCount = maxCount;
        }

        public long getSecond() {
            return second;
        }

        public void setSecond(long second) {
            this.second = second;
        }

        public int getCount() {
            return count;
        }

        public void setCount(int count) {
            this.count = count;
        }

        public int getMaxCount() {
            return maxCount;
        }

        public void setMaxCount(int maxCount) {
            this.maxCount = maxCount;
        }
    }
}
