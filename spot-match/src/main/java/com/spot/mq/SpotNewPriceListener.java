package com.spot.mq;

import com.spot.dto.mq.PriceMessage;
import com.spot.entity.ConfigSymbol;
import com.spot.service.ConfigSymbolService;
import com.spot.service.NewMatchingEngine;
import com.spot.utils.JsonUtil;
import com.spot.utils.MessageIdFilter;
import com.spot.utils.PriceCache;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * <p>
 * 现货价格更新MQ消息监听器 - 处理spot_new_price消息
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Slf4j
public class SpotNewPriceListener implements MessageListenerConcurrently {

    private final NewMatchingEngine newMatchingEngine;
    private final ConfigSymbolService configSymbolService;
    private final MessageIdFilter messageIdFilter;

    public SpotNewPriceListener(NewMatchingEngine newMatchingEngine, ConfigSymbolService configSymbolService, MessageIdFilter messageIdFilter) {
        this.newMatchingEngine = newMatchingEngine;
        this.configSymbolService = configSymbolService;
        this.messageIdFilter = messageIdFilter;
    }

    @Override
    public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> messages,
                                                    ConsumeConcurrentlyContext context) {
        try {
            for (MessageExt message : messages) {
                String messageId = message.getMsgId();

                // 检查消息ID是否已处理过，如果是则直接ACK
                if (messageIdFilter.isProcessed(messageId)) {
                    continue;
                }

                String messageBody = new String(message.getBody(), StandardCharsets.UTF_8);
                String topic = message.getTopic();
                String tags = message.getTags();

                try {
                    // 处理价格消息
                    handlePriceMessage(messageBody, topic, tags, message);

                    // 消息处理成功后标记为已处理
                    messageIdFilter.markAsProcessed(messageId);

                } catch (Exception e) {
                    log.error("处理单条价格MQ消息失败 - MessageId: {}", messageId, e);
                    throw e; // 重新抛出异常，让整个批次重试
                }
            }

            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;

        } catch (Exception e) {
            log.error("处理价格MQ消息批次时发生错误", e);
            // 消息处理失败，返回RECONSUME_LATER会重试
            return ConsumeConcurrentlyStatus.RECONSUME_LATER;
        }
    }

    /**
     * 处理价格消息
     *
     * @param messageBody 消息体JSON
     * @param topic       主题
     * @param tags        标签
     * @param message     原始消息
     */
    private void handlePriceMessage(String messageBody, String topic, String tags, MessageExt message) {
        try {
            // 解析价格消息
            PriceMessage priceMessage = JsonUtil.fromJson(messageBody, PriceMessage.class);
            if (priceMessage == null) {
                log.error("价格消息JSON解析失败 - Body: {}", messageBody);
                return;
            }

            // 验证消息内容
            if (priceMessage.getSymbol() == null || priceMessage.getSymbol().trim().isEmpty()) {
                log.error("价格消息缺少symbol字段 - Message: {}", priceMessage);
                return;
            }

            if (priceMessage.getPrice() == null) {
                log.error("价格消息缺少price字段 - Message: {}", priceMessage);
                return;
            }

            // 如果消息中没有时间戳，使用当前UTC时间
            if (priceMessage.getTimestamp() == null) {
                priceMessage.setTimestamp(com.spot.utils.TimeUtils.currentUtcTimestamp());
            }

            // 更新价格缓存
            PriceCache.updatePrice(priceMessage);

            newMatchingEngine.processOnPriceUpdate(priceMessage.getSymbol(), priceMessage.getPrice());

        } catch (Exception e) {
            log.error("处理价格消息失败 - Topic: {}, MsgId: {}, Body: {}", topic, message.getMsgId(), messageBody, e);
            throw e;
        }
    }
}
