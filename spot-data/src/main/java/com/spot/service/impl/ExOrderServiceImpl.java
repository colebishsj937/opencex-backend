package com.spot.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.dto.mq.OrderMessage;
import com.spot.entity.ExOrder;
import com.spot.enums.OrderStatus;
import com.spot.mapper.ExOrderMapper;
import com.spot.service.ExOrderService;
import com.spot.utils.TimeUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * 交易所订单 Service 实现类
 */
@Slf4j
@Service
public class ExOrderServiceImpl extends ServiceImpl<ExOrderMapper, ExOrder> implements ExOrderService {

    @Autowired
    private ExOrderMapper exOrderMapper;

    @Autowired(required = false)
    private DefaultMQProducer mqProducer;

    @Value("${rocketmq.topic.match:SPOT_MATCH_}")
    private String matchTopic;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelTimeoutInitOrder(ExOrder order) {
        try {

            // 检查订单状态是否仍为INIT或PENDING_CANCEL
            Integer currentStatus = order.getStatus();
            if (!OrderStatus.INIT.getCode().equals(currentStatus) &&
                    !OrderStatus.PENDING_CANCEL.getCode().equals(currentStatus)) {
                log.debug("订单状态已变更，跳过 - OrderId: {}, CurrentStatus: {}",
                        order.getId(), currentStatus);
                return false;
            }

            // 获取交易对信息
            String symbol = order.getSymbol();
            if (symbol == null || symbol.isEmpty()) {
                log.warn("订单缺少交易对信息，跳过 - OrderId: {}", order.getId());
                return false;
            }

            // 更新订单状态为 PENDING_CANCEL(5)
            order.setStatus(OrderStatus.PENDING_CANCEL.getCode());
            order.setMtime(TimeUtils.now());
            int updateResult = exOrderMapper.updateById(order);
            if (updateResult <= 0) {
                log.warn("更新订单状态失败 - OrderId: {}", order.getId());
                return false;
            }

            // 构建撤单消息
            OrderMessage cancelMessage = buildCancelOrderMessage(order, symbol);

            // 发送撤单消息到MQ
            sendCancelOrderMessage(cancelMessage, symbol);

            log.info("✅ 超时订单撤单处理成功 - OrderId: {}, Symbol: {}, UserId: {}, Ctime: {}",
                    order.getId(), symbol, order.getUserId(), order.getCtime());
            return true;

        } catch (Exception e) {
            log.error("❌ 处理超时订单撤单失败 - OrderId: {}, Error: {}",
                    order.getId(), e.getMessage(), e);
            throw e;
        }
    }

    /**
     * 构建撤单消息
     *
     * @param order 订单信息
     * @param symbol 交易对
     * @return 撤单消息
     */
    private OrderMessage buildCancelOrderMessage(ExOrder order, String symbol) {
        OrderMessage cancelMessage = new OrderMessage();

        // 复制订单基本信息
        cancelMessage.setId(order.getId());
        cancelMessage.setUserId(order.getUserId());
        cancelMessage.setSymbol(symbol);
        cancelMessage.setSide(order.getSide());
        cancelMessage.setPrice(order.getPrice());
        cancelMessage.setVolume(order.getVolume());
        cancelMessage.setFeeRateMaker(order.getFeeRateMaker());
        cancelMessage.setFeeRateTaker(order.getFeeRateTaker());
        cancelMessage.setFee(order.getFee() != null ? order.getFee() : BigDecimal.ZERO);
        cancelMessage.setDealVolume(order.getDealVolume() != null ? order.getDealVolume() : BigDecimal.ZERO);
        cancelMessage.setDealMoney(order.getDealMoney() != null ? order.getDealMoney() : BigDecimal.ZERO);
        cancelMessage.setAvgPrice(order.getAvgPrice() != null ? order.getAvgPrice() : BigDecimal.ZERO);
        cancelMessage.setType(order.getType());
        cancelMessage.setSource(order.getSource());
        cancelMessage.setRefundVolume(order.getRefundVolume() != null ? order.getRefundVolume() : BigDecimal.ZERO);

        // 设置撤单状态
        cancelMessage.setStatus(OrderStatus.PENDING_CANCEL.getCode());

        // 设置时间
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        cancelMessage.setCtime(now);
        cancelMessage.setMtime(now);

        // 设置消息ID（用于幂等性检查，必需字段）
        cancelMessage.setMessageId(UUID.randomUUID().toString().replace("-", ""));

        return cancelMessage;
    }

    /**
     * 发送撤单消息
     *
     * @param cancelMessage 撤单消息
     * @param symbol 交易对
     */
    private void sendCancelOrderMessage(OrderMessage cancelMessage, String symbol) {
        if (mqProducer == null) {
            log.warn("MQ生产者未配置，跳过发送撤单消息 - OrderId: {}", cancelMessage.getId());
            return;
        }

        try {
            // 转换为JSON字符串
            String messageBody = JSON.toJSONString(cancelMessage);
            String topic = matchTopic + symbol;
            Message message = new Message(topic, messageBody.getBytes(StandardCharsets.UTF_8));

            // 发送MQ消息
            SendResult sendResult = mqProducer.send(message);
            log.info("撤单消息发送成功 - OrderId: {}, Symbol: {}, Topic: {}, MsgId: {}",
                    cancelMessage.getId(), symbol, topic, sendResult.getMsgId());
        } catch (Exception e) {
            log.error("发送撤单消息失败 - OrderId: {}, Symbol: {}, Error: {}",
                    cancelMessage.getId(), symbol, e.getMessage(), e);
            throw new RuntimeException("发送撤单消息失败: " + e.getMessage(), e);
        }
    }
}
