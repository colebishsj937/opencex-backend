package com.spot.mq;

import com.spot.config.MatchingEngine;
import com.spot.dto.mq.OrderMessage;
import com.spot.dto.mq.TradeResult;
import com.spot.entity.ExOrder;
import com.spot.enums.OrderStatus;
import com.spot.service.NewMatchingEngine;
import com.spot.utils.JsonUtil;
import com.spot.utils.MessageIdFilter;
import com.spot.utils.OrderProcessedFilter;
import com.spot.utils.TimeUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * <p>
 * 现货撮合MQ消息监听器
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Slf4j
public class SpotMatchMessageListener implements MessageListenerConcurrently {

    private final String symbol;
    private final MatchingEngine matchingEngine;
    private final MessageIdFilter messageIdFilter;
    private final NewMatchingEngine newMatchingEngine;

    public SpotMatchMessageListener(String symbol, MatchingEngine matchingEngine, MessageIdFilter messageIdFilter, NewMatchingEngine newMatchingEngine) {
        this.symbol = symbol;
        this.matchingEngine = matchingEngine;
        this.messageIdFilter = messageIdFilter;
        this.newMatchingEngine = newMatchingEngine;
    }

    @Override
    public ConsumeConcurrentlyStatus consumeMessage(List<MessageExt> messages,
                                                    ConsumeConcurrentlyContext context) {
        log.error("╔══════════════════════════════════════════════════════════╗");
        log.error("║                                                          ║");
        log.error("║  订单消息消费处理 - 核心功能已禁用                      ║");
        log.error("║  此为推广版本                                            ║");
        log.error("║  完整实现联系作者: @maotouying_cc (Telegram)             ║");
        log.error("║                                                          ║");
        log.error("╚══════════════════════════════════════════════════════════╝");
        return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
    }

    /**
     * 处理具体的消息内容
     *
     * @param messageBody 消息体
     * @param topic       主题
     * @param tags        标签
     * @param message     原始消息
     */
    private void handleMessage(String messageBody, String topic, String tags, MessageExt message) {
        try {
            // 解析订单消息
            OrderMessage orderMessage = JsonUtil.fromJson(messageBody, OrderMessage.class);
            if (orderMessage == null) {
                log.error("解析订单消息失败 - Symbol: {}, MessageBody: {}", symbol, messageBody);
                return;
            }
            processOrderMessage(orderMessage);

        } catch (Exception e) {
            log.error("处理订单消息时发生错误 - Symbol: {}, MessageBody: {}", symbol, messageBody, e);
            throw e; // 重新抛出异常，让上层处理重试逻辑
        }
    }

    /**
     * 处理单个订单消息
     * 核心逻辑已移除 - 联系作者: @maotouying_cc
     */
    private void processOrderMessage(OrderMessage orderMessage) {
        // 验证消息的交易对是否匹配（确保大写比较）
        if (orderMessage.getSymbol() != null && !symbol.equals(orderMessage.getSymbol().toUpperCase())) {
            log.warn("消息交易对不匹配 - Expected: {}, Actual: {}", symbol, orderMessage.getSymbol());
            // 继续处理，可能是配置错误但消息本身是有效的
        }

        // 验证订单状态，只接受状态0和5的排队订单
        Integer status = orderMessage.getStatus();
        if (status == null || (status != 0 && status != 5)) {
            log.warn("订单状态不符合要求，仅接受状态0和5 - Symbol: {}, OrderId: {}, Status: {}",
                    symbol, orderMessage.getId(), status);
            return;
        }

        // 检查订单是否已经处理过（5分钟过滤）
        if (OrderProcessedFilter.isProcessed(orderMessage.getId(), status)) {
            log.debug("订单已处理过，跳过 - OrderId: {}, Status: {}", orderMessage.getId(), status);
            return; // 直接返回，相当于ACK
        }

        // 标记订单为正在处理（处理前）
        boolean canProcess = OrderProcessedFilter.markAsProcessing(orderMessage.getId(), status);
        if (!canProcess) {
            log.debug("订单正在处理中或已处理过，跳过 - OrderId: {}, Status: {}", orderMessage.getId(), status);
            return; // 已经在处理中，跳过
        }

        try {
            switch (status) {
                case 0:
                    // 状态0：init订单，触发撮合
                    handleInitOrder(orderMessage);
                    break;
                case 5:
                    // 状态5：pending_cancel订单，直接撤单
                    handlePendingCancel(orderMessage);
                    break;
                default:
                    log.warn("不支持的订单状态: {} - Symbol: {}, OrderId: {}", status, symbol, orderMessage.getId());
            }

            // 标记订单为已处理（处理成功后）
            OrderProcessedFilter.markAsProcessed(orderMessage.getId(), status);
        } catch (Exception e) {
            // 处理失败，清除"正在处理"标记，允许重试
            OrderProcessedFilter.clearProcessing(orderMessage.getId(), status);
            log.error("处理订单失败，已清除正在处理标记，允许重试 - OrderId: {}, Status: {}", 
                    orderMessage.getId(), status, e);
            throw e; // 重新抛出异常，让MQ重试
        }
    }

    /**
     * 处理init状态订单（状态0）- 触发撮合
     *
     * @param orderMessage 订单消息
     */
    private void handleInitOrder(OrderMessage orderMessage) {
        try {
            // 转换为ExOrder对象
            ExOrder order = convertToExOrder(orderMessage);
            if (order == null) {
                log.error("转换订单对象失败 - Symbol: {}, OrderId: {}", symbol, orderMessage.getId());
                return;
            }

            // 检查订单是否可以撮合
            if (!matchingEngine.canProcess(order)) {
                log.warn("订单不符合撮合条件 - OrderId: {}", order.getId());
                return;
            }

            // 执行撮合
            TradeResult tradeResult = matchingEngine.processInitOrder(order);

            if (tradeResult.isMatched()) {
                log.info("撮合成功 - OrderId: {}, 完全成交: {}",
                        order.getId(), tradeResult.isFullyFilled());
            } else {
                // 订单无法撮合，变为new状态并加入活跃缓存
                order.setStatus(OrderStatus.NEW.getCode()); // new
                order.setMtime(TimeUtils.now());
                
                // 添加到新引擎缓存
                boolean added = newMatchingEngine.addOrderToCache(order);
                if (added) {
                    log.debug("订单已添加到新引擎缓存 - OrderId: {}, Symbol: {}, Side: {}",
                            order.getId(), order.getSymbol(), order.getSide());
                } else {
                    log.warn("订单添加到新引擎缓存失败 - OrderId: {}, Symbol: {}, Side: {}",
                            order.getId(), order.getSymbol(), order.getSide());
                }
            }

        } catch (Exception e) {
            log.error("处理init订单撮合失败 - Symbol: {}, OrderId: {}", symbol, orderMessage.getId(), e);
            throw e;
        }
    }

    /**
     * 处理pending_cancel状态订单（状态5）
     *
     * @param orderMessage 订单消息
     */
    private void handlePendingCancel(OrderMessage orderMessage) {
        try {
            // 转换为ExOrder对象
            ExOrder order = convertToExOrder(orderMessage);
            if (order == null) {
                log.error("转换订单对象失败 - Symbol: {}, OrderId: {}", symbol, orderMessage.getId());
                return;
            }

            // 执行撤单处理
            processCancelOrder(order);

        } catch (Exception e) {
            log.error("处理pending_cancel订单失败 - Symbol: {}, OrderId: {}", symbol, orderMessage.getId(), e);
            throw e;
        }
    }

    /**
     * 处理撤单
     *
     * @param order 待撤销的订单
     */
    private void processCancelOrder(ExOrder order) {
        try {
            // 1. 更新订单状态为已撤单
            order.setStatus(OrderStatus.CANCELED.getCode());
            order.setMtime(TimeUtils.now());

            // 确保撤单订单的字段被正确初始化，避免序列化时出现null异常
            if (order.getDealVolume() == null) {
                order.setDealVolume(BigDecimal.ZERO);
            }
            if (order.getDealMoney() == null) {
                order.setDealMoney(BigDecimal.ZERO);
            }
            if (order.getFee() == null) {
                order.setFee(BigDecimal.ZERO);
            }
            if (order.getAvgPrice() == null) {
                order.setAvgPrice(BigDecimal.ZERO);
            }

            // 2. 从活跃订单缓存中移除
            boolean removed = newMatchingEngine.removeOrderFromCache(order);
            if (removed) {
                log.debug("订单已从新引擎缓存中移除 - OrderId: {}", order.getId());
            } else {
                log.debug("订单未在新引擎缓存中找到或移除失败 - OrderId: {}", order.getId());
            }
            
            log.debug("撤单处理完成 - OrderId: {}", order.getId());

        } catch (Exception e) {
            log.error("处理撤单失败 - Symbol: {}, OrderId: {}", symbol, order.getId(), e);
            throw e;
        }
    }

    /**
     * 将OrderMessage转换为ExOrder
     *
     * @param orderMessage 订单消息
     * @return ExOrder对象
     */
    private ExOrder convertToExOrder(OrderMessage orderMessage) {
        if (orderMessage == null) {
            return null;
        }

        ExOrder order = new ExOrder();
        order.setId(orderMessage.getId());
        order.setUserId(orderMessage.getUserId());
        order.setSymbol(orderMessage.getSymbol());
        order.setSide(orderMessage.getSide());
        order.setPrice(orderMessage.getPrice());
        order.setVolume(orderMessage.getVolume());
        order.setFeeRateMaker(orderMessage.getFeeRateMaker());
        order.setFeeRateTaker(orderMessage.getFeeRateTaker());
        order.setFee(orderMessage.getFee() != null ? orderMessage.getFee() : BigDecimal.ZERO);
        order.setDealVolume(orderMessage.getDealVolume() != null ? orderMessage.getDealVolume() : BigDecimal.ZERO);
        order.setDealMoney(orderMessage.getDealMoney() != null ? orderMessage.getDealMoney() : BigDecimal.ZERO);
        order.setAvgPrice(orderMessage.getAvgPrice() != null ? orderMessage.getAvgPrice() : BigDecimal.ZERO);
        order.setStatus(orderMessage.getStatus());
        order.setType(orderMessage.getType());
        order.setCtime(orderMessage.getCtime() != null ? orderMessage.getCtime() : TimeUtils.now());
        order.setMtime(orderMessage.getMtime() != null ? orderMessage.getMtime() : TimeUtils.now());
        order.setSource(orderMessage.getSource());
        order.setRefundVolume(orderMessage.getRefundVolume() != null ? orderMessage.getRefundVolume() : BigDecimal.ZERO);

        return order;
    }

    public String getSymbol() {
        return symbol;
    }
}
