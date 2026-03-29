package com.spot.mq;

import com.spot.config.RocketMQConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * <p>
 * 交易结果消费者管理器 - 动态管理交易对的MQ消费者
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Component
@Slf4j
public class TradeResultConsumerManager {

    @Autowired
    private RocketMQConfig rocketMQConfig;

    @Autowired
    private TradeResultListener tradeResultListener;

    /**
     * 存储已创建的交易结果消息监听器
     * Key: symbol (交易对)
     * Value: 是否已创建
     */
    private final ConcurrentHashMap<String, Boolean> createdConsumers = new ConcurrentHashMap<>();

    /**
     * 为指定的交易对列表创建MQ消费者
     * @param symbols 交易对列表
     * @return 成功创建的消费者数量
     */
    public int createConsumersForSymbols(List<String> symbols) {
        if (symbols == null || symbols.isEmpty()) {
            log.warn("交易对列表为空，跳过MQ消费者创建");
            return 0;
        }

        int successCount = 0;
        
        for (String symbol : symbols) {
            try {
                if (createConsumerForSymbol(symbol)) {
                    successCount++;
                }
            } catch (Exception e) {
                log.error("为交易对 [{}] 创建MQ消费者时发生异常", symbol, e);
            }
        }

        return successCount;
    }

    /**
     * 为单个交易对创建MQ消费者
     * @param symbol 交易对
     * @return 是否创建成功
     */
    public boolean createConsumerForSymbol(String symbol) {
        if (symbol == null || symbol.trim().isEmpty()) {
            log.warn("交易对符号为空，跳过创建");
            return false;
        }

        // 检查是否已经存在
        if (rocketMQConfig.hasConsumerForSymbol(symbol) || createdConsumers.containsKey(symbol)) {
            return true;
        }

        try {
            // 创建并启动消费者（使用同一个监听器实例）
            boolean success = rocketMQConfig.createConsumerForSymbol(symbol, tradeResultListener);
            
            if (success) {
                // 标记为已创建
                createdConsumers.put(symbol, true);
            }
            
            return success;

        } catch (Exception e) {
            log.error("为交易对 [{}] 创建MQ消费者失败", symbol, e);
            return false;
        }
    }

    /**
     * 关闭指定交易对的MQ消费者
     * @param symbol 交易对
     */
    public void shutdownConsumerForSymbol(String symbol) {
        try {
            // 关闭MQ消费者
            rocketMQConfig.shutdownConsumer(symbol);
            
            // 移除标记
            createdConsumers.remove(symbol);

        } catch (Exception e) {
            log.error("关闭交易对 [{}] 的MQ消费者时发生错误", symbol, e);
        }
    }

    /**
     * 获取所有活跃的消费者交易对
     * @return 交易对集合
     */
    public Set<String> getActiveConsumerSymbols() {
        return rocketMQConfig.getAllConsumers().keySet();
    }

    /**
     * 获取活跃消费者数量
     * @return 消费者数量
     */
    public int getActiveConsumerCount() {
        return rocketMQConfig.getConsumerCount();
    }

    /**
     * 获取消费者状态信息
     * @return 状态信息
     */
    public String getConsumerStatus() {
        Set<String> activeSymbols = getActiveConsumerSymbols();
        return String.format("活跃MQ消费者: %d 个, 交易对: %s", 
                activeSymbols.size(), activeSymbols);
    }

    /**
     * 检查指定交易对是否有活跃的消费者
     * @param symbol 交易对
     * @return 是否存在
     */
    public boolean hasConsumerForSymbol(String symbol) {
        return rocketMQConfig.hasConsumerForSymbol(symbol);
    }

    /**
     * 关闭所有MQ消费者
     */
    public void shutdownAllConsumers() {
        Set<String> symbols = getActiveConsumerSymbols();
        for (String symbol : symbols) {
            shutdownConsumerForSymbol(symbol);
        }
        
        createdConsumers.clear();
    }
}
