package com.spot.mq;

import com.spot.config.MatchingEngine;
import com.spot.config.RocketMQConfig;
import com.spot.service.ConfigSymbolService;
import com.spot.service.NewMatchingEngine;
import com.spot.utils.MessageIdFilter;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * <p>
 * 消息消费者管理器 - 动态管理交易对的MQ消费者
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Component
@Slf4j
public class MessageConsumerManager {

    @Autowired
    private RocketMQConfig rocketMQConfig;
    
    @Autowired
    private MatchingEngine matchingEngine;
    
    @Autowired
    private DefaultMQProducer mqProducer;
    
    @Autowired
    private NewMatchingEngine newMatchingEngine;
    
    @Autowired
    private ConfigSymbolService configSymbolService;

    @Autowired
    private MessageIdFilter messageIdFilter;

    /**
     * 存储已创建的交易撮合消息监听器
     * Key: symbol (交易对)
     * Value: SpotMatchMessageListener
     */
    private final ConcurrentHashMap<String, SpotMatchMessageListener> matchMessageListeners = new ConcurrentHashMap<>();

    /**
     * 价格消息监听器（全局唯一）
     */
    private SpotNewPriceListener priceMessageListener;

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
        if (rocketMQConfig.hasConsumerForSymbol(symbol)) {
            return true;
        }

        try {
            // 创建消息监听器，注入MatchingEngine、MessageIdFilter和NewMatchingEngine依赖
            SpotMatchMessageListener messageListener = new SpotMatchMessageListener(symbol, matchingEngine, messageIdFilter, newMatchingEngine);
            
            // 创建并启动消费者
            boolean success = rocketMQConfig.createConsumerForSymbol(symbol, messageListener);
            
            if (success) {
                // 存储消息监听器
                matchMessageListeners.put(symbol, messageListener);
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
            
            // 移除消息监听器
            matchMessageListeners.remove(symbol);

        } catch (Exception e) {
            log.error("关闭交易对 [{}] 的MQ消费者时发生错误", symbol, e);
        }
    }

    /**
     * 重新创建指定交易对的MQ消费者（先关闭再创建）
     * @param symbol 交易对
     * @return 是否成功
     */
    public boolean recreateConsumerForSymbol(String symbol) {
        // 先关闭现有的消费者
        shutdownConsumerForSymbol(symbol);
        
        // 稍微等待一下，确保资源释放
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        
        // 重新创建
        return createConsumerForSymbol(symbol);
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
        
        matchMessageListeners.clear();
    }

    /**
     * 创建价格更新消费者
     * @return 是否创建成功
     */
    public boolean createPriceConsumer() {
        String topic = com.spot.utils.Constant.MQ_TOPIC_PRICE;
        String consumerGroup = com.spot.utils.Constant.MQ_CONSUMER_GROUP_PRICE;
        
        try {
            // 检查价格消费者是否已经存在
            if (rocketMQConfig.hasConsumerForTopic(topic)) {
                return true;
            }

            // 创建价格消息监听器
            if (priceMessageListener == null) {
                priceMessageListener = new SpotNewPriceListener(newMatchingEngine, configSymbolService, messageIdFilter);
            }
            
            // 创建并启动价格消费者（从最新消息开始消费）
            return rocketMQConfig.createPriceUpdateConsumer(topic, consumerGroup, priceMessageListener);

        } catch (Exception e) {
            log.error("创建价格更新MQ消费者失败 - Topic: {}", topic, e);
            return false;
        }
    }

    /**
     * 关闭价格更新消费者
     */
    public void shutdownPriceConsumer() {
        String topic = com.spot.utils.Constant.MQ_TOPIC_PRICE;
        try {
            rocketMQConfig.shutdownTopicConsumer(topic);
            priceMessageListener = null;
        } catch (Exception e) {
            log.error("关闭价格更新MQ消费者时发生错误 - Topic: {}", topic, e);
        }
    }

    /**
     * 获取价格消息监听器
     * @return 价格消息监听器
     */
    public SpotNewPriceListener getPriceMessageListener() {
        return priceMessageListener;
    }
}
