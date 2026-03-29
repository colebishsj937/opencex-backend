package com.spot.mq;

import com.spot.dto.mq.TradeResult;
import com.spot.entity.ExOrder;
import com.spot.enums.OrderStatus;
import com.spot.service.TradeResultService;
import com.spot.utils.JsonUtil;
import com.spot.utils.MessageIdFilter;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * <p>
 * 交易结果MQ消息监听器 - 监听撮合引擎的交易结果
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Slf4j
@Component
public class TradeResultListener implements MessageListenerConcurrently {

    @Autowired
    private TradeResultService tradeResultService;

    @Autowired
    private MessageIdFilter messageIdFilter;

    @Override
    public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> messages,
                                                    ConsumeConcurrentlyContext context) {
        try {
            for (MessageExt message : messages) {
                String messageId = message.getMsgId();
                String userMessageId = message.getUserProperty("messageId");
                
                // 优先使用消息属性中的messageId（用于幂等处理）
                String idempotentKey = userMessageId != null ? userMessageId : messageId;
                
                // 检查消息ID是否已处理过，如果是则直接ACK
                if (messageIdFilter.isProcessed(idempotentKey)) {
                    log.debug("消息已处理过，跳过 - MessageId: {}", idempotentKey);
                    continue;
                }

                String messageBody = new String(message.getBody(), StandardCharsets.UTF_8);
                String topic = message.getTopic();
                String tags = message.getTags();

                try {
                    // 处理消息
                    handleMessage(messageBody, topic, tags, message);
                    
                    // 消息处理成功后标记为已处理
                    messageIdFilter.markAsProcessed(idempotentKey);
                    
                } catch (Exception e) {
                    log.error("处理单条MQ消息失败 - MessageId: {}, Topic: {}", idempotentKey, topic, e);
                    throw e; // 重新抛出异常，让整个批次重试
                }
            }

            return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;

        } catch (Exception e) {
            log.error("处理MQ消息批次时发生错误", e);
            // 消息处理失败，返回RECONSUME_LATER会重试
            return ConsumeConcurrentlyStatus.RECONSUME_LATER;
        }
    }

    /**
     * 处理具体的消息内容
     * 根据TradeResult中takerOrder的订单状态来处理，而不是根据标签
     * @param messageBody 消息体
     * @param topic 主题
     * @param tags 标签（保留参数但不使用）
     * @param message 原始消息
     */
    private void handleMessage(String messageBody, String topic, String tags, MessageExt message) {
        try {
            // 解析交易结果消息
            TradeResult tradeResult = JsonUtil.fromJson(messageBody, TradeResult.class);
            if (tradeResult == null) {
                log.error("解析交易结果消息失败 - Topic: {}, MessageBody: {}", topic, messageBody);
                return;
            }

            // 获取takerOrder的订单状态
            ExOrder takerOrder = tradeResult.getTakerOrder();
            if (takerOrder == null) {
                log.error("TradeResult中takerOrder为空，无法判断处理类型 - Topic: {}, MessageBody: {}", topic, messageBody);
                return;
            }

            Integer orderStatus = takerOrder.getStatus();
            if (orderStatus == null) {
                log.error("takerOrder的status为空，无法判断处理类型 - OrderId: {}, Topic: {}", 
                        takerOrder.getId(), topic);
                return;
            }

            // 根据订单状态判断处理类型
            if (OrderStatus.CANCELED.getCode().equals(orderStatus)) {
                // 状态4：已撤单 -> 撤单结果
                tradeResultService.processCancelResult(tradeResult);
            } else if (OrderStatus.FILLED.getCode().equals(orderStatus)) {
                // 状态2：已成交 或 状态3：部分成交 -> 成交结果
                tradeResultService.processTradeResult(tradeResult);
            } else if (OrderStatus.NEW.getCode().equals(orderStatus)) {
                // 状态1：新订单（挂单） -> 挂单结果
                tradeResultService.processPendingOrder(tradeResult);
            } else {
                log.warn("未知的订单状态，跳过处理 - OrderId: {}, Status: {}, Topic: {}", 
                        takerOrder.getId(), orderStatus, topic);
            }

        } catch (Exception e) {
            log.error("处理交易结果消息时发生错误 - Topic: {}, MessageBody: {}", 
                    topic, messageBody, e);
            throw e; // 重新抛出异常，让上层处理重试逻辑
        }
    }
}
