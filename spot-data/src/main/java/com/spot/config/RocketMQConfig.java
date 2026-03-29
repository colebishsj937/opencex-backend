package com.spot.config;

import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.common.consumer.ConsumeFromWhere;
import org.apache.rocketmq.common.protocol.heartbeat.MessageModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import javax.annotation.PreDestroy;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/**
 * <p>
 * RocketMQ配置类 - 管理动态消费者创建
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Configuration
@Slf4j
public class RocketMQConfig {

    @Value("${rocketmq.name-server:}")
    private String nameServer;

    @Value("${rocketmq.consumer.group:spot-data-group}")
    private String consumerGroup;

    @Value("${rocketmq.consumer.consume-thread-min:5}")
    private int consumeThreadMin;

    @Value("${rocketmq.consumer.consume-thread-max:20}")
    private int consumeThreadMax;

    @Value("${rocketmq.consumer.consume-message-batch-max-size:1}")
    private int consumeMessageBatchMaxSize;

    /**
     * 存储动态创建的消费者
     * Key: symbol (交易对) 或 topic (主题)
     * Value: DefaultMQPushConsumer
     */
    private final ConcurrentMap<String, DefaultMQPushConsumer> consumers = new ConcurrentHashMap<>();

    /**
     * 为指定交易对创建MQ消费者
     * @param symbol 交易对（如：BTCUSDT）
     * @param messageListener 消息监听器
     * @return 是否创建成功
     */
    public boolean createConsumerForSymbol(String symbol, org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently messageListener) {
        if (consumers.containsKey(symbol)) {
            log.warn("交易对 [{}] 的消费者已存在，跳过创建", symbol);
            return true;
        }

        try {
            String topic = "SPOT_TRADE_" + symbol;
            String consumerGroupName = consumerGroup + "_" + symbol;

            // 创建消费者实例
            DefaultMQPushConsumer consumer = new DefaultMQPushConsumer();
            consumer.setNamesrvAddr(nameServer);
            consumer.setConsumerGroup(consumerGroupName);
            consumer.setInstanceName("SPOT_DATA_" + symbol);

            // 设置消费模式为集群消费
            consumer.setMessageModel(MessageModel.CLUSTERING);

            // 设置从最新消息开始消费（跳过历史消息）
            consumer.setConsumeFromWhere(ConsumeFromWhere.CONSUME_FROM_LAST_OFFSET);

            // 设置线程池参数
            consumer.setConsumeThreadMin(consumeThreadMin);
            consumer.setConsumeThreadMax(consumeThreadMax);
            consumer.setConsumeMessageBatchMaxSize(consumeMessageBatchMaxSize);

            // 优化消费性能参数
            consumer.setPullInterval(0); // 立即拉取，无延迟
            consumer.setPullBatchSize(1); // 批量拉取消息数
            consumer.setConsumeTimeout(1); // 消费超时时间（分钟）

            // 订阅主题
            consumer.subscribe(topic, "*");

            // 设置消息监听器
            consumer.setMessageListener(messageListener);

            // 启动消费者
            consumer.start();

            // 存储到管理器中
            consumers.put(symbol, consumer);

            log.info("✅ 成功为交易对 [{}] 创建MQ消费者，Topic: {}, ConsumerGroup: {}",
                    symbol, topic, consumerGroupName);
            return true;

        } catch (MQClientException e) {
            log.error("为交易对 [{}] 创建MQ消费者失败", symbol, e);
            return false;
        }
    }

    /**
     * 关闭指定交易对的消费者
     * @param symbol 交易对
     */
    public void shutdownConsumer(String symbol) {
        DefaultMQPushConsumer consumer = consumers.remove(symbol);
        if (consumer != null) {
            try {
                consumer.shutdown();
            } catch (Exception e) {
                log.error("关闭交易对 [{}] 的MQ消费者时发生错误", symbol, e);
            }
        }
    }

    /**
     * 获取所有活跃的消费者信息
     * @return 消费者信息
     */
    public ConcurrentMap<String, DefaultMQPushConsumer> getAllConsumers() {
        return new ConcurrentHashMap<>(consumers);
    }

    /**
     * 获取消费者数量
     * @return 消费者数量
     */
    public int getConsumerCount() {
        return consumers.size();
    }

    /**
     * 检查指定交易对是否有活跃的消费者
     * @param symbol 交易对
     * @return 是否存在消费者
     */
    public boolean hasConsumerForSymbol(String symbol) {
        return consumers.containsKey(symbol);
    }

    /**
     * 应用关闭时清理所有消费者
     */
    @PreDestroy
    public void destroy() {
        consumers.forEach((symbol, consumer) -> {
            try {
                consumer.shutdown();
            } catch (Exception e) {
                log.error("关闭交易对 [{}] 的MQ消费者时发生错误", symbol, e);
            }
        });
        consumers.clear();
    }
}
