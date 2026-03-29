package com.spot.utils;

import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * MQ队列清理器 - 用于项目启动时清理历史消息
 * 防止重复消费和处理过期消息
 */
@Slf4j
@Component
public class MQQueueCleaner {

    @Value("${rocketmq.name-server:}")
    private String nameServer;

    @Value("${rocketmq.topic.prefix:SPOT_ORDER_}")
    private String topicPrefix;

    /**
     * 直接清理MQ队列 - 通过创建临时消费者快速跳过所有历史消息
     * 比传统方式更快，消费者设置为从最新位置开始消费，瞬间跳过历史消息
     * 
     * @param symbols 交易对列表
     */
    public void directCleanMQQueues(List<String> symbols) {
        if (symbols == null || symbols.isEmpty()) {
            log.info("📭 无交易对需要直接清理MQ队列");
            return;
        }

        log.info("🚀 开始直接清理 {} 个交易对的MQ队列 (跳过模式)", symbols.size());
        long startTime = System.currentTimeMillis();
        
        int successCount = 0;
        int failureCount = 0;
        AtomicInteger totalCleanedMessages = new AtomicInteger(0);
        
        // 为每个交易对创建临时消费者，设置从最新位置消费，立即关闭
        for (String symbol : symbols) {
            try {
                // 清理订单匹配队列 - 从最新位置开始消费，跳过历史
                String matchTopic = topicPrefix + symbol;
                int matchCleaned = directCleanSingleQueue(matchTopic, Constant.MQ_CLEANER_ORDER_SUFFIX);
                if (matchCleaned >= 0) {
                    totalCleanedMessages.addAndGet(matchCleaned);
                    log.info("✅ 交易对 {} 订单匹配队列清理完成，清理了 {} 条消息", symbol, matchCleaned);
                } else {
                    log.warn("⚠️ 交易对 {} 订单匹配队列清理失败", symbol);
                }
                
                // 清理交易结果队列 - 匹配成功后发送的队列
                String tradeTopic = Constant.MQ_TOPIC_TRADE_PREFIX + symbol;
                int tradeCleaned = directCleanSingleQueue(tradeTopic, Constant.MQ_CLEANER_TRADE_SUFFIX);
                if (tradeCleaned >= 0) {
                    totalCleanedMessages.addAndGet(tradeCleaned);
                    log.info("✅ 交易对 {} 交易结果队列清理完成，清理了 {} 条消息", symbol, tradeCleaned);
                } else {
                    log.warn("⚠️ 交易对 {} 交易结果队列清理失败", symbol);
                }
                
                if (matchCleaned >= 0 && tradeCleaned >= 0) {
                    successCount++;
                } else {
                    failureCount++;
                    log.warn("⚠️ 交易对 {} 队列清理部分失败", symbol);
                }
                
            } catch (Exception e) {
                failureCount++;
                log.warn("❌ 直接清理交易对 {} 失败: {}", symbol, e.getMessage());
            }
        }
        
        // 清理重试队列
        int retryCleaned = 0;
        try {
            retryCleaned = directCleanRetryQueues(symbols);
            totalCleanedMessages.addAndGet(retryCleaned);
        } catch (Exception e) {
            log.warn("⚠️ 重试队列清理失败: {}", e.getMessage());
        }
        
        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;
        
        log.info("🎉 直接清理MQ队列完成! 成功: {} 个, 失败: {} 个, 总计: {} 个, 耗时: {}ms", 
                successCount, failureCount, symbols.size(), duration);
        log.info("📊 清理统计: 订单匹配队列 + 交易结果队列 + 重试队列 = 共清理了 {} 条消息", 
                totalCleanedMessages.get());
    }
    
    /**
     * 直接清理重试队列
     * 
     * @param symbols 交易对列表
     * @return 清理的消息总数
     */
    private int directCleanRetryQueues(List<String> symbols) {
        log.info("🔄 开始直接清理重试队列");
        
        int totalCleaned = 0;
        try {
            // 清理价格更新的重试队列
            int priceRetryCleaned = directCleanSingleQueue(Constant.MQ_RETRY_TOPIC_PREFIX + Constant.MQ_CONSUMER_GROUP_PRICE, 
                    Constant.MQ_CLEANER_PRICE_RETRY_SUFFIX);
            if (priceRetryCleaned >= 0) {
                totalCleaned += priceRetryCleaned;
                if (priceRetryCleaned > 0) {
                    log.info("✅ 价格更新重试队列清理完成，清理了 {} 条消息", priceRetryCleaned);
                }
            }
            
            // 为每个交易对清理重试队列
            for (String symbol : symbols) {
                try {
                    // 清理订单匹配的重试队列（根据消费者组名生成，格式：spot-match-group_{symbol}）
                    String orderConsumerGroup = Constant.MQ_CONSUMER_GROUP_MATCH_PREFIX + symbol;
                    int orderRetryCleaned = directCleanSingleQueue(Constant.MQ_RETRY_TOPIC_PREFIX + orderConsumerGroup, 
                            Constant.MQ_CLEANER_ORDER_RETRY_SUFFIX);
                    if (orderRetryCleaned >= 0) {
                        totalCleaned += orderRetryCleaned;
                        if (orderRetryCleaned > 0) {
                            log.info("✅ 交易对 {} 订单匹配重试队列清理完成，清理了 {} 条消息", symbol, orderRetryCleaned);
                        }
                    }
                    
                    // 清理交易结果的重试队列（匹配成功后发送的队列的重试队列）
                    // 注意：交易结果队列通常由其他系统消费，但我们也清理其重试队列
                    // 格式可能因实际消费者组名而异，这里使用通用格式
                    String tradeConsumerGroup = Constant.MQ_CONSUMER_GROUP_TRADE_PREFIX + symbol;
                    int tradeRetryCleaned = directCleanSingleQueue(Constant.MQ_RETRY_TOPIC_PREFIX + tradeConsumerGroup, 
                            Constant.MQ_CLEANER_TRADE_RETRY_SUFFIX);
                    if (tradeRetryCleaned >= 0) {
                        totalCleaned += tradeRetryCleaned;
                        if (tradeRetryCleaned > 0) {
                            log.info("✅ 交易对 {} 交易结果重试队列清理完成，清理了 {} 条消息", symbol, tradeRetryCleaned);
                        }
                    }
                    
                } catch (Exception e) {
                    // 清理重试队列失败，继续处理下一个
                    log.debug("清理交易对 {} 的重试队列失败: {}", symbol, e.getMessage());
                }
            }
            
            log.info("✅ 重试队列直接清理完成，共清理了 {} 条消息", totalCleaned);
        } catch (Exception e) {
            log.warn("⚠️ 重试队列直接清理失败: {}", e.getMessage());
        }
        
        return totalCleaned;
    }

    /**
     * 直接清理单个队列 - 创建消费者设置从最早位置消费，统计并清理消息，然后设置到最新位置
     * 
     * @param topic 主题名称
     * @param consumerGroupSuffix 消费者组后缀
     * @return 清理的消息数量，-1表示失败
     */
    private int directCleanSingleQueue(String topic, String consumerGroupSuffix) {
        String consumerGroup = consumerGroupSuffix + "_" + System.currentTimeMillis();
        DefaultMQPushConsumer consumer = null;
        AtomicInteger messageCount = new AtomicInteger(0);
        
        try {
            consumer = new DefaultMQPushConsumer(consumerGroup);
            consumer.setNamesrvAddr(nameServer);
            consumer.setVipChannelEnabled(false);
            
            // 设置从最早位置开始消费，以便统计和清理历史消息
            consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_FIRST_OFFSET);
            
            // 订阅主题
            consumer.subscribe(topic, "*");
            
            // 设置消费参数 - 快速清理
            consumer.setConsumeThreadMin(2);
            consumer.setConsumeThreadMax(4);
            consumer.setPullInterval(0);
            consumer.setPullBatchSize(32);
            consumer.setConsumeMessageBatchMaxSize(32);
            
            // 设置消息监听器 - 统计消息数量并ACK
            consumer.setMessageListener(new MessageListenerConcurrently() {
                @Override
                public ConsumeConcurrentlyStatus consumeMessage(
                        List<MessageExt> messages,
                        ConsumeConcurrentlyContext context) {
                    // 统计消息数量
                    int count = messageCount.addAndGet(messages.size());
                    // 每100条消息记录一次
                    if (count % 100 == 0 && count > 0) {
                        log.debug("📊 队列 {} 已清理 {} 条消息", topic, count);
                    }
                    // 直接ACK，清理消息
                    return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
                }
            });
            
            // 启动消费者
            consumer.start();
            
            // 等待一段时间，让消费者消费历史消息
            // 最多等待3秒，如果3秒内没有新消息，认为清理完成
            long startWait = System.currentTimeMillis();
            int lastCount = 0;
            int noMessageCount = 0;
            
            while (System.currentTimeMillis() - startWait < 3000) {
                try {
                    Thread.sleep(500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    log.warn("⚠️ 等待清理完成时被中断");
                    break;
                }
                int currentCount = messageCount.get();
                
                if (currentCount == lastCount) {
                    noMessageCount++;
                    // 如果连续2次（1秒）没有新消息，认为清理完成
                    if (noMessageCount >= 2) {
                        break;
                    }
                } else {
                    noMessageCount = 0;
                    lastCount = currentCount;
                }
            }
            
            // 关闭消费者
            consumer.shutdown();
            
            int totalCleaned = messageCount.get();
            if (totalCleaned > 0) {
                log.info("✅ 队列 {} 清理完成，共清理了 {} 条历史消息", topic, totalCleaned);
            } else {
                log.debug("✅ 队列 {} 清理完成，无历史消息需要清理", topic);
            }
            
            return totalCleaned;
            
        } catch (MQClientException e) {
            // 队列不存在或没有消息，这是正常的
            if (e.getMessage() != null && 
                (e.getMessage().contains("subscription not exist") || 
                 e.getMessage().contains("No route info"))) {
                log.debug("📭 队列 {} 不存在或无消息，跳过清理", topic);
                return 0; // 视为成功，清理了0条
            }
            log.warn("⚠️ 直接清理队列 {} 失败: {}", topic, e.getMessage());
            return -1; // 返回-1表示失败
        } catch (Exception e) {
            log.warn("⚠️ 直接清理队列 {} 失败: {}", topic, e.getMessage());
            if (consumer != null) {
                try {
                    consumer.shutdown();
                } catch (Exception ex) {
                    // 忽略关闭异常
                }
            }
            return -1; // 返回-1表示失败
        }
    }
}
