package com.spot.service;

import com.spot.dto.mq.TradeRecord;
import com.spot.dto.mq.TradeResult;
import com.spot.entity.ConfigSymbol;
import com.spot.entity.ExOrder;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.enums.OrderSide;
import com.spot.enums.OrderStatus;
import com.spot.enums.OrderType;
import com.spot.utils.FeeCalculator;
import com.spot.utils.JsonUtil;
import com.spot.utils.PriceCache;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.exception.MQClientException;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import com.spot.utils.TimeUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * <p>
 * 新匹配引擎 - 基于最新价格的匹配逻辑
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Component
@Slf4j
public class NewMatchingEngine {

    @Autowired
    private DefaultMQProducer mqProducer;
    
    @Autowired
    private ConfigSymbolService configSymbolService;
    
    @Autowired
    private ConfigCoinSymbolService configCoinSymbolService;

    /**
     * 新匹配引擎缓存Map（按交易对分组）
     * Key: symbol_side (例如: BTCUSDT_BUY, BTCUSDT_SELL)
     * Value: 订单列表（买单价格降序，卖单价格升序）
     */
    private static final ConcurrentHashMap<String, List<ExOrder>> NEW_ENGINE_CACHE = new ConcurrentHashMap<>();

    /**
     * 处理新进入的init状态订单（状态0）- 新匹配引擎逻辑
     * 核心撮合逻辑已移除 - 联系作者获取完整实现
     */
    public TradeResult processInitOrder(ExOrder newOrder, String symbol) {
        log.error("╔════════════════════════════════════════════════════════╗");
        log.error("║                                                        ║");
        log.error("║   【订单撮合核心功能已禁用】                          ║");
        log.error("║                                                        ║");
        log.error("║   此为推广版本 - 联系作者获取完整功能实现             ║");
        log.error("║   Telegram: @maotouying_cc                             ║");
        log.error("║                                                        ║");
        log.error("╚════════════════════════════════════════════════════════╝");
        return new TradeResult();
    }

    /**
     * 处理市价单 - 直接按最新价格成交
     * 核心撮合逻辑已移除 - 联系作者获取完整实现
     */
    private TradeResult processMarketOrder(ExOrder marketOrder, String symbol, BigDecimal latestPrice) {
        log.error("▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓");
        log.error("市价单撮合功能 - 代码已移除");
        log.error("联系作者: @maotouying_cc (Telegram)");
        log.error("获取完整实现");
        log.error("▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓▓");
        return new TradeResult();
    }

    /**
     * 处理限价单 - 对比最新价格决定是否成交
     * 核心逻辑已移除 - 联系作者获取完整实现
     */
    private TradeResult processLimitOrder(ExOrder limitOrder, String symbol, BigDecimal latestPrice) {
        log.error("█████████████████████████████████████████████████████");
        log.error("█ 限价单撮合核心功能已禁用                         █");
        log.error("█ 联系作者: @maotouying_cc 获取完整实现             █");
        log.error("█████████████████████████████████████████████████████");
        return new TradeResult();
    }

    /**
     * 判断限价单是否可以成交
     * 买单限价：订单价格 >= 当前价格时才能成交
     * 卖单限价：订单价格 <= 当前价格时才能成交
     */
    private boolean canLimitOrderExecute(ExOrder limitOrder, BigDecimal latestPrice) {
        if (latestPrice == null || limitOrder.getPrice() == null) {
            log.warn("价格信息不完整，无法判断限价单成交条件 - OrderId: {}, OrderPrice: {}, LatestPrice: {}", 
                    limitOrder.getId(), limitOrder.getPrice(), latestPrice);
            return false;
        }

        String side = limitOrder.getSide();
        BigDecimal orderPrice = limitOrder.getPrice();
        
        if ("BUY".equals(side)) {
            // 买单限价：订单价格 >= 当前价格时才能成交
            return orderPrice.compareTo(latestPrice) >= 0;
        } else if ("SELL".equals(side)) {
            // 卖单限价：订单价格 <= 当前价格时才能成交
            return orderPrice.compareTo(latestPrice) <= 0;
        } else {
            log.warn("未知的订单方向 - OrderId: {}, Side: {}", limitOrder.getId(), side);
            return false;
        }
    }

    /**
     * 将限价单添加到缓存中等待匹配
     */
    private TradeResult addLimitOrderToCache(ExOrder limitOrder, String symbol) {
        String side = limitOrder.getSide();
        String cacheKey = symbol.toUpperCase() + "_" + side;

        NEW_ENGINE_CACHE.compute(cacheKey, (key, orders) -> {
            if (orders == null) {
                orders = new ArrayList<>();
            }
            
            // 根据买卖方向使用不同的插入策略
            if ("BUY".equals(side)) {
                // 买单：价格从高到低排序，时间从早到晚
                insertBuyOrder(orders, limitOrder);
            } else if ("SELL".equals(side)) {
                // 卖单：价格从低到高排序，时间从早到晚
                insertSellOrder(orders, limitOrder);
            }
            
            return orders;
        });

        // 设置订单状态为挂单
        limitOrder.setStatus(OrderStatus.NEW.getCode());
        limitOrder.setMtime(TimeUtils.now());

        TradeResult result = new TradeResult();
        result.setTakerOrder(limitOrder);
        return result;
    }

    /**
     * 插入买单到有序列表中（价格从高到低，时间从早到晚）
     */
    private void insertBuyOrder(List<ExOrder> orders, ExOrder newOrder) {
        int insertIndex = 0;
        for (int i = 0; i < orders.size(); i++) {
            ExOrder existingOrder = orders.get(i);
            // 价格高的在前面，价格相同时时间早的在前面
            if (newOrder.getPrice().compareTo(existingOrder.getPrice()) > 0 ||
                (newOrder.getPrice().compareTo(existingOrder.getPrice()) == 0 && 
                 newOrder.getCtime() != null && existingOrder.getCtime() != null &&
                 newOrder.getCtime().compareTo(existingOrder.getCtime()) <= 0)) {
                insertIndex = i;
                break;
            }
            insertIndex = i + 1;
        }
        orders.add(insertIndex, newOrder);
    }

    /**
     * 插入卖单到有序列表中（价格从低到高，时间从早到晚）
     */
    private void insertSellOrder(List<ExOrder> orders, ExOrder newOrder) {
        int insertIndex = 0;
        for (int i = 0; i < orders.size(); i++) {
            ExOrder existingOrder = orders.get(i);
            // 价格低的在前面，价格相同时时间早的在前面
            if (newOrder.getPrice().compareTo(existingOrder.getPrice()) < 0 ||
                (newOrder.getPrice().compareTo(existingOrder.getPrice()) == 0 && 
                 newOrder.getCtime() != null && existingOrder.getCtime() != null &&
                 newOrder.getCtime().compareTo(existingOrder.getCtime()) <= 0)) {
                insertIndex = i;
                break;
            }
            insertIndex = i + 1;
        }
        orders.add(insertIndex, newOrder);
    }

    /**
     * 执行限价单交易 - 按当前价格成交
     */
    private TradeResult executeLimitOrderTrade(ExOrder limitOrder, String symbol, BigDecimal latestPrice) {
        TradeResult result = new TradeResult();
        result.setTakerOrder(limitOrder);
        result.setMatchTime(TimeUtils.now());

        // 新匹配引擎：限价单按当前价格成交
        BigDecimal tradePrice = latestPrice;
        BigDecimal totalVolume = limitOrder.getVolume();
        BigDecimal refundVolume = BigDecimal.ZERO;
        ConfigSymbol symbolConfig = configSymbolService.getConfigSymbol(symbol);
        
        // 检查是否满足最小交易数量
        if (isSmallRemainder(symbol, totalVolume, tradePrice)) {
            // 不满足最小数量，订单取消
            limitOrder.setStatus(OrderStatus.CANCELED.getCode());
            limitOrder.setMtime(TimeUtils.now());
            return result; // 返回未匹配结果
        }
        
        // 计算成交数量和金额
        BigDecimal tradeVolume, tradeAmount;
        if (OrderSide.BUY.getCode().equals(limitOrder.getSide())) {
            // 限价买单：按当前价格计算能买到的数量
            BigDecimal totalPrice = limitOrder.getPrice().multiply(limitOrder.getVolume());
            int volumePre = symbolConfig != null && symbolConfig.getVolumePre() != null ? symbolConfig.getVolumePre() : 8;
            tradeVolume = totalPrice.divide(latestPrice, volumePre, RoundingMode.DOWN);
            // 先格式化成交数量
            tradeVolume = formatVolume(tradeVolume, symbol);

            // 确保成交数量不能超过下单数量
            if (tradeVolume.compareTo(totalVolume) > 0) {
                tradeVolume = totalVolume;
                // 重新格式化成交数量
                tradeVolume = formatVolume(tradeVolume, symbol);
            }

            tradeAmount = tradeVolume.multiply(latestPrice);

            // 买单：回退金额 = 下单金额 - 实际成交金额
            refundVolume = totalPrice.subtract(tradeAmount);
        } else {
            // 限价卖单：直接按下单数量成交
            tradeVolume = limitOrder.getVolume();
            // 先格式化成交数量，再计算成交金额
            tradeVolume = formatVolume(tradeVolume, symbol);
            tradeAmount = tradeVolume.multiply(latestPrice);
            refundVolume = BigDecimal.ZERO;
        }

        // 计算手续费
        BigDecimal fee = FeeCalculator.calculateOrderFee(limitOrder, tradePrice, tradeVolume,
                limitOrder.getFeeRateTaker(), OrderSide.BUY.getCode().equals(limitOrder.getSide()),
                configSymbolService, configCoinSymbolService);

        limitOrder.setFee(fee);
        limitOrder.setDealVolume(formatVolume(tradeVolume, symbol));
        limitOrder.setDealMoney(formatPrice(tradeAmount, symbol));
        limitOrder.setAvgPrice(tradePrice);
        
        // 设置退回数量
        if (refundVolume.compareTo(BigDecimal.ZERO) > 0) {
            limitOrder.setRefundVolume(refundVolume);
        }
        
        // 根据是否有退回数量决定订单状态
        if (refundVolume.compareTo(BigDecimal.ZERO) > 0) {
            // 有退回，完全成交（回退部分不足最小交易单位）
            limitOrder.setStatus(OrderStatus.FILLED.getCode());
            result.setFullyFilled(false);
        } else {
            // 完全成交
            limitOrder.setStatus(OrderStatus.FILLED.getCode());
            result.setFullyFilled(true);
        }
        
        limitOrder.setMtime(TimeUtils.now());

        // 创建交易记录
        TradeRecord tradeRecord = new TradeRecord();
        tradeRecord.setSymbol(symbol);
        tradeRecord.setTradePrice(formatPrice(tradePrice, symbol));
        tradeRecord.setTradeVolume(formatVolume(tradeVolume, symbol));
        tradeRecord.setTradeAmount(formatPrice(tradeAmount, symbol));
        tradeRecord.setTradeTime(TimeUtils.now());
        tradeRecord.setTakerOrderId(limitOrder.getId());
        tradeRecord.setTakerUserId(limitOrder.getUserId());
        tradeRecord.setTakerSide(limitOrder.getSide());
        tradeRecord.setTakerFee(fee);

        // 用户订单成交：用户为taker，系统为maker
        tradeRecord.setMakerOrderId(0L); // 系统对手单ID
        tradeRecord.setMakerUserId(1); // 系统用户ID
        tradeRecord.setMakerSide(OrderSide.BUY.getCode().equals(limitOrder.getSide()) ? OrderSide.SELL.getCode() : OrderSide.BUY.getCode()); // 对手方向
        tradeRecord.setMakerFee(BigDecimal.ZERO); // 系统对手单手续费为0

        result.setTradeRecord(tradeRecord);
        result.setMatched(true);
        result.setFullyFilled(true);

        return result;
    }

    /**
     * 没有价格信息时的处理
     */
    private TradeResult processOrderWithoutPrice(ExOrder order, String symbol) {
        // 市价单不进入缓存，直接全部回退
        if (order.getType() != null && order.getType().equals(OrderType.MARKET.getCode())) {
            log.warn("市价单没有最新价格信息，全部回退 - Symbol: {}, OrderId: {}, Volume: {}",
                    symbol, order.getId(), order.getVolume());

            // 市价单全部回退
            BigDecimal refundVolume = order.getVolume();
            order.setRefundVolume(refundVolume);
            order.setStatus(OrderStatus.FILLED.getCode());
            order.setMtime(TimeUtils.now());

            TradeResult result = new TradeResult();
            result.setTakerOrder(order);
            result.setFullyFilled(true);

            return result;
        }

        // 限价单：更新订单状态为new并加入缓存
        order.setStatus(OrderStatus.NEW.getCode());
        order.setMtime(LocalDateTime.now());

        addOrderToNewEngineCache(order, symbol);

        return new TradeResult(); // 返回空结果表示未匹配
    }

    /**
     * 添加订单到新引擎缓存（公共方法）
     * 从订单中获取 symbol，如果订单没有 symbol 则返回 false
     * 
     * @param order 订单对象
     * @return 是否成功添加到缓存
     */
    public boolean addOrderToCache(ExOrder order) {
        if (order == null) {
            log.warn("订单为空，无法添加到缓存");
            return false;
        }

        String symbol = order.getSymbol();
        if (symbol == null || symbol.trim().isEmpty()) {
            log.warn("订单交易对为空，无法添加到缓存 - OrderId: {}", order.getId());
            return false;
        }

        addOrderToNewEngineCache(order, symbol);
        return true;
    }

    /**
     * 添加订单到新引擎缓存（内部方法）
     */
    private void addOrderToNewEngineCache(ExOrder order, String symbol) {
        String side = order.getSide();
        String cacheKey = symbol.toUpperCase() + "_" + side;

        NEW_ENGINE_CACHE.compute(cacheKey, (key, orders) -> {
            if (orders == null) {
                orders = new java.util.concurrent.CopyOnWriteArrayList<>();
            }

            // 插入到正确位置保持排序
            insertOrderInSortedPosition(orders, order, side);
            return orders;
        });
    }

    /**
     * 将订单插入到排序位置
     */
    private void insertOrderInSortedPosition(List<ExOrder> orders, ExOrder newOrder, String side) {
        if (orders.isEmpty()) {
            orders.add(newOrder);
            return;
        }

        int insertIndex = findInsertPosition(orders, newOrder, side);
        orders.add(insertIndex, newOrder);
    }

    /**
     * 找到插入位置
     */
    private int findInsertPosition(List<ExOrder> orders, ExOrder newOrder, String side) {
        // 处理新订单价格为null（市价单）的情况
        if (newOrder.getPrice() == null) {
            // 市价单有最高优先级，找到第一个非市价单的位置
            for (int i = 0; i < orders.size(); i++) {
                ExOrder existingOrder = orders.get(i);
                if (existingOrder.getPrice() != null) {
                    return i; // 插入到第一个限价单前面
                } else {
                    // 都是市价单，按时间排序（时间越早越前面）
                    if (newOrder.getCtime() != null && existingOrder.getCtime() != null &&
                        newOrder.getCtime().isBefore(existingOrder.getCtime())) {
                        return i;
                    }
                }
            }
            return orders.size(); // 所有订单都是市价单，插入到末尾
        }

        for (int i = 0; i < orders.size(); i++) {
            ExOrder existingOrder = orders.get(i);

            // 如果现有订单是市价单，新的限价单应该在它后面
            if (existingOrder.getPrice() == null) {
                continue;
            }

            if (OrderSide.BUY.getCode().equals(side)) {
                // 买单：价格降序，同价格时间升序
                int priceCompare = newOrder.getPrice().compareTo(existingOrder.getPrice());
                if (priceCompare > 0) {
                    return i; // 新订单价格更高，插入到前面
                } else if (priceCompare == 0) {
                    // 价格相同，比较时间
                    if (newOrder.getCtime() != null && existingOrder.getCtime() != null &&
                        newOrder.getCtime().isBefore(existingOrder.getCtime())) {
                        return i; // 时间更早，插入到前面
                    }
                }
            } else {
                // 卖单：价格升序，同价格时间升序
                int priceCompare = newOrder.getPrice().compareTo(existingOrder.getPrice());
                if (priceCompare < 0) {
                    return i; // 新订单价格更低，插入到前面
                } else if (priceCompare == 0) {
                    // 价格相同，比较时间
                    if (newOrder.getCtime() != null && existingOrder.getCtime() != null &&
                        newOrder.getCtime().isBefore(existingOrder.getCtime())) {
                        return i; // 时间更早，插入到前面
                    }
                }
            }
        }

        return orders.size(); // 插入到末尾
    }

    /**
     * 价格更新时触发的匹配逻辑
     */
    public void processOnPriceUpdate(String symbol, BigDecimal newPrice) {
        // 处理买单
        processOrdersOnPriceUpdate(symbol, OrderSide.BUY.getCode(), newPrice);

        // 处理卖单
        processOrdersOnPriceUpdate(symbol, OrderSide.SELL.getCode(), newPrice);
    }

    /**
     * 判断价格更新时限价单是否可以成交
     * 买单限价：订单价格 >= 新价格时才能成交
     * 卖单限价：订单价格 <= 新价格时才能成交
     */
    private boolean canLimitOrderExecuteOnPriceUpdate(ExOrder order, BigDecimal newPrice, String side) {
        if (newPrice == null || order.getPrice() == null) {
            log.warn("价格信息不完整，无法判断限价单成交条件 - OrderId: {}, OrderPrice: {}, NewPrice: {}", 
                    order.getId(), order.getPrice(), newPrice);
            return false;
        }

        BigDecimal orderPrice = order.getPrice();
        
        if ("BUY".equals(side)) {
            // 买单限价：订单价格 >= 新价格时才能成交
            return orderPrice.compareTo(newPrice) >= 0;
        } else if ("SELL".equals(side)) {
            // 卖单限价：订单价格 <= 新价格时才能成交
            return orderPrice.compareTo(newPrice) <= 0;
        } else {
            log.warn("未知的订单方向 - OrderId: {}, Side: {}", order.getId(), side);
            return false;
        }
    }

    /**
     * 价格更新时处理特定方向的订单
     */
    private void processOrdersOnPriceUpdate(String symbol, String side, BigDecimal newPrice) {
        String cacheKey = symbol.toUpperCase() + "_" + side;
        List<ExOrder> orders = NEW_ENGINE_CACHE.get(cacheKey);

        if (orders == null || orders.isEmpty()) {
            return;
        }

        // 遍历订单，找到能成交的订单
        // 收集需要移除的订单ID，避免在遍历过程中修改CopyOnWriteArrayList
        java.util.Set<Long> ordersToRemove = new java.util.HashSet<>();
        
        for (ExOrder order : orders) {
            // 检查限价单是否满足成交条件
            if (canLimitOrderExecuteOnPriceUpdate(order, newPrice, side)) {
                // 能成交，执行交易（价格变动吃单：用户为maker，系统为taker）
                TradeResult result = executePriceUpdateTrade(order, symbol, newPrice);

                if (result.isMatched()) {
                    // 标记为需要移除的订单
                    ordersToRemove.add(order.getId());

                    // 发送交易结果到MQ
                    sendTradeResultToMQ(symbol, result);
                } else {
                    // 订单因最小数量限制被取消，也要从缓存中移除
                    ordersToRemove.add(order.getId());
                }
            } else {
                // 遇到第一个不能成交的订单，退出循环
                break;
            }
        }
        
        // 批量移除已处理的订单
        if (!ordersToRemove.isEmpty()) {
            orders.removeIf(order -> ordersToRemove.contains(order.getId()));
        }
    }

    /**
     * 发送交易结果到MQ
     */
    private void sendTradeResultToMQ(String symbol, TradeResult tradeResult) {
        if (symbol == null || tradeResult == null) {
            return;
        }

        try {
            // 生成唯一的消息ID（用于幂等处理）
            String messageId = generateMessageId(tradeResult);
            tradeResult.setMessageId(messageId);

                // 构建Topic名称
                String topic = com.spot.utils.Constant.MQ_TOPIC_TRADE_PREFIX + symbol.toUpperCase();

            // 序列化交易结果
            String jsonContent = JsonUtil.toJson(tradeResult);
            if (jsonContent == null) {
                log.error("交易结果序列化失败 - Symbol: {}", symbol);
                return;
            }

            // 根据操作类型设置不同的tag
            String tag;
            if (tradeResult.isCanceled()) {
                tag = "CANCEL_RESULT";
            } else if (tradeResult.isMatched()) {
                tag = "TRADE_RESULT";
            } else {
                tag = "ORDER_PENDING"; // 挂单状态
            }

            // 创建消息
            Message message = new Message(
                    topic,
                    tag,
                    jsonContent.getBytes(StandardCharsets.UTF_8)
            );

            // 设置消息属性
            message.putUserProperty("symbol", symbol);
            message.putUserProperty("engine", "NEW"); // 标识新引擎
            message.putUserProperty("messageId", messageId); // 消息ID用于幂等处理
            if (tradeResult.getTakerOrder() != null) {
                message.putUserProperty("orderId", String.valueOf(tradeResult.getTakerOrder().getId()));
            }
            message.putUserProperty("matched", String.valueOf(tradeResult.isMatched()));

            if (tradeResult.isMatched()) {
                message.putUserProperty("fullyFilled", String.valueOf(tradeResult.isFullyFilled()));
            }

            // 发送消息
            log.info("📤 准备发送新引擎交易结果到MQ - Symbol: {}, Topic: {}, Tag: {}, MessageId: {}, OrderId: {}",
                    symbol, topic, tag, messageId,
                    tradeResult.getTakerOrder() != null ? tradeResult.getTakerOrder().getId() : "N/A");
            SendResult sendResult = mqProducer.send(message);

            if (SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
                log.info("📤 新引擎交易结果发送成功 - Symbol: {}, Topic: {}, Tag: {}, MessageId: {}, RocketMQMsgId: {}, OrderId: {}",
                        symbol, topic, tag, messageId, sendResult.getMsgId(),
                        tradeResult.getTakerOrder() != null ? tradeResult.getTakerOrder().getId() : "N/A");
            } else {
                log.warn("⚠️ 新引擎交易结果发送失败 - Symbol: {}, Topic: {}, Tag: {}, MessageId: {}, SendStatus: {}",
                        symbol, topic, tag, messageId, sendResult.getSendStatus());
            }

        } catch (MQClientException e) {
            // 检查是否是Producer已关闭的错误
            if (e.getMessage() == null || !e.getMessage().contains("SHUTDOWN_ALREADY")) {
                // 其他MQ客户端异常
                log.warn("发送新引擎交易结果到MQ时发生MQ客户端异常 - Symbol: {}", symbol, e);
            }
            // 注意：MQ发送失败不应该影响撮合/撤单流程，所以这里只记录日志
        } catch (Exception e) {
            log.error("发送新引擎交易结果到MQ时发生错误 - Symbol: {}", symbol, e);
            // 注意：MQ发送失败不应该影响撮合/撤单流程，所以这里只记录日志
        }
    }

    /**
     * 生成唯一的消息ID（用于幂等处理）
     * 格式：订单ID_时间戳_UUID
     */
    private String generateMessageId(TradeResult tradeResult) {
        StringBuilder sb = new StringBuilder();
        
        // 添加订单ID（如果有）
        if (tradeResult.getTakerOrder() != null && tradeResult.getTakerOrder().getId() != null) {
            sb.append(tradeResult.getTakerOrder().getId());
        } else {
            sb.append("UNKNOWN");
        }
        
        // 添加时间戳
        sb.append("_").append(System.currentTimeMillis());
        
        // 添加UUID确保唯一性
        sb.append("_").append(UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        
        return sb.toString();
    }

    /**
     * 获取新引擎缓存
     */
    public static ConcurrentHashMap<String, List<ExOrder>> getNewEngineCache() {
        return NEW_ENGINE_CACHE;
    }

    /**
     * 获取指定交易对和方向的缓存订单
     */
    public static List<ExOrder> getCacheOrders(String symbol, String side) {
        String cacheKey = symbol.toUpperCase() + "_" + side;
        return NEW_ENGINE_CACHE.get(cacheKey);
    }

    /**
     * 从新引擎缓存中移除订单（公共方法）
     * 
     * @param order 要移除的订单
     * @return 是否成功移除
     */
    public boolean removeOrderFromCache(ExOrder order) {
        if (order == null) {
            log.warn("订单为空，无法从缓存中移除");
            return false;
        }

        // 检查订单ID是否为null
        if (order.getId() == null) {
            log.warn("订单ID为null，无法从缓存中移除 - Symbol: {}, Side: {}",
                    order.getSymbol(), order.getSide());
            return false;
        }

        // 检查订单交易对和方向是否为null
        if (order.getSymbol() == null || order.getSide() == null) {
            log.warn("订单交易对或方向为null，无法从缓存中移除 - OrderId: {}, Symbol: {}, Side: {}",
                    order.getId(), order.getSymbol(), order.getSide());
            return false;
        }

        try {
            String key = order.getSymbol().toUpperCase() + "_" + order.getSide();
            List<ExOrder> orders = NEW_ENGINE_CACHE.get(key);
            
            if (orders == null || orders.isEmpty()) {
                log.debug("缓存中未找到订单列表 - OrderId: {}, Key: {}", order.getId(), key);
                return false;
            }

            // 从列表中移除订单
            boolean removed = orders.removeIf(o -> {
                if (o == null || o.getId() == null) {
                    return false;
                }
                return java.util.Objects.equals(o.getId(), order.getId());
            });

            if (removed) {
                log.debug("从新引擎缓存中移除订单成功 - OrderId: {}, Key: {}", order.getId(), key);
            } else {
                log.debug("新引擎缓存中未找到该订单 - OrderId: {}, Key: {}", order.getId(), key);
            }

            return removed;

        } catch (Exception e) {
            log.error("从新引擎缓存中移除订单时发生错误 - OrderId: {}, Symbol: {}, Side: {}",
                    order.getId(), order.getSymbol(), order.getSide(), e);
            return false;
        }
    }

    /**
     * 判断是否为小额剩余（通用版本）
     */
    private boolean isSmallRemainder(String symbol, BigDecimal remainingVolume, BigDecimal currentPrice) {
        try {
            ConfigSymbol symbolConfig = configSymbolService.getConfigSymbol(symbol);
            if (symbolConfig == null) {
                return false;
            }

            // 获取最小交易数量和金额
            BigDecimal minTradeVolume = getMinTradeVolume(symbolConfig);
            BigDecimal minTradeAmount = getMinTradeAmount(symbolConfig);

            // 检查数量是否不足最小单位的2倍
            if (remainingVolume.compareTo(minTradeVolume.multiply(new BigDecimal("2"))) < 0) {
                return true;
            }

            // 检查金额是否不足最小单位的2倍
            BigDecimal remainingAmount = remainingVolume.multiply(currentPrice);
            if (remainingAmount.compareTo(minTradeAmount.multiply(new BigDecimal("2"))) < 0) {
                return true;
            }

            return false;
        } catch (Exception e) {
            log.error("检查小额剩余时发生错误 - Symbol: {}", symbol, e);
            return false;
        }
    }

    /**
     * 通过交易对获取最小交易数量
     */
    private BigDecimal getMinTradeVolumeForSymbol(String symbol) {
        ConfigSymbol symbolConfig = configSymbolService.getConfigSymbol(symbol);
        if (symbolConfig != null) {
            return getMinTradeVolume(symbolConfig);
        }
        return new BigDecimal("0.00000001"); // 默认最小单位
    }

    /**
     * 获取最小交易数量
     */
    private BigDecimal getMinTradeVolume(ConfigSymbol symbolConfig) {
        if (symbolConfig.getVolumePre() != null) {
            // 根据精度计算最小单位：如果精度是4，最小单位是0.0001
            BigDecimal minVolume = BigDecimal.ONE.divide(BigDecimal.TEN.pow(symbolConfig.getVolumePre()), symbolConfig.getVolumePre(), RoundingMode.HALF_UP);
            return minVolume;
        }
        return new BigDecimal("0.00000001"); // 默认最小单位
    }

    /**
     * 获取最小交易金额
     */
    private BigDecimal getMinTradeAmount(ConfigSymbol symbolConfig) {
        if (symbolConfig.getPricePre() != null) {
            // 根据精度计算最小单位：如果精度是4，最小单位是0.0001
            BigDecimal minAmount = BigDecimal.ONE.divide(BigDecimal.TEN.pow(symbolConfig.getPricePre()), symbolConfig.getPricePre(), RoundingMode.HALF_UP);
            return minAmount;
        }
        return new BigDecimal("0.00000001"); // 默认最小单位
    }

    /**
     * 执行价格变动吃单交易 - 用户为maker，系统为taker
     */
    private TradeResult executePriceUpdateTrade(ExOrder userOrder, String symbol, BigDecimal newPrice) {
        TradeResult result = new TradeResult();
        result.setMakerOrder(userOrder); // 用户订单作为maker
        result.setMatchTime(TimeUtils.now());
        
        // 新匹配引擎：价格变动吃单按用户挂单价格成交
        BigDecimal tradePrice = userOrder.getPrice();
        BigDecimal totalVolume = userOrder.getVolume();
        BigDecimal tradeAmount;
        BigDecimal refundVolume = BigDecimal.ZERO;

        // 检查是否满足最小交易数量
        if (isSmallRemainder(symbol, totalVolume, tradePrice)) {
            // 不满足最小数量，订单取消
            userOrder.setStatus(OrderStatus.CANCELED.getCode());
            userOrder.setMtime(TimeUtils.now());
            return result; // 返回未匹配结果
        }

        // 成交数量就是下单的数量
        BigDecimal tradeVolume = totalVolume;
        // 先格式化成交数量，再计算成交金额
        tradeVolume = formatVolume(tradeVolume, symbol);
        tradeAmount = tradeVolume.multiply(tradePrice);

        // 计算回退金额（只有买单才有回退金额）
        if (OrderSide.BUY.getCode().equals(userOrder.getSide())) {
            // 买单：回退金额 = 下单金额 - 实际成交金额
            BigDecimal orderAmount = totalVolume.multiply(userOrder.getPrice());
            refundVolume = orderAmount.subtract(tradeAmount);
        } else {
            // 卖单：没有回退金额
            refundVolume = BigDecimal.ZERO;
        }

        // 计算手续费（用户为maker，使用maker费率）
        BigDecimal userFee = FeeCalculator.calculateOrderFee(userOrder, tradePrice, tradeVolume,
                userOrder.getFeeRateMaker(), OrderSide.BUY.getCode().equals(userOrder.getSide()),
                configSymbolService, configCoinSymbolService);

        userOrder.setFee(userFee);
        userOrder.setDealVolume(formatVolume(tradeVolume, symbol));
        userOrder.setDealMoney(formatPrice(tradeAmount, symbol));
        userOrder.setAvgPrice(tradePrice);
        

        // 根据是否有退回数量决定订单状态
        if (refundVolume.compareTo(BigDecimal.ZERO) > 0) {
            // 有退回，完全成交（回退部分不足最小交易单位）
            userOrder.setStatus(OrderStatus.FILLED.getCode());
            result.setFullyFilled(false);
        } else {
            // 完全成交
            userOrder.setStatus(OrderStatus.FILLED.getCode());
            result.setFullyFilled(true);
        }
        
        userOrder.setMtime(TimeUtils.now());

        // 设置退回数量
        if (refundVolume.compareTo(BigDecimal.ZERO) > 0) {
            userOrder.setRefundVolume(refundVolume);
        }

        // 创建交易记录（价格变动吃单：系统为taker，用户为maker）
        TradeRecord tradeRecord = new TradeRecord();
        tradeRecord.setSymbol(symbol);
        tradeRecord.setTradePrice(formatPrice(tradePrice, symbol));
        tradeRecord.setTradeVolume(formatVolume(tradeVolume, symbol));
        tradeRecord.setTradeAmount(formatPrice(tradeAmount, symbol));
        tradeRecord.setTradeTime(TimeUtils.now());

        // 系统为taker
        tradeRecord.setTakerOrderId(0L); // 系统订单ID
        tradeRecord.setTakerUserId(1); // 系统用户ID
        tradeRecord.setTakerSide(userOrder.getSide().equals("BUY") ? "SELL" : "BUY"); // 系统方向与用户相反
        tradeRecord.setTakerFee(BigDecimal.ZERO); // 系统手续费为0

        // 用户为maker
        tradeRecord.setMakerOrderId(userOrder.getId());
        tradeRecord.setMakerUserId(userOrder.getUserId());
        tradeRecord.setMakerSide(userOrder.getSide());
        tradeRecord.setMakerFee(userFee);

        result.setTradeRecord(tradeRecord);
        result.setMatched(true);
        result.setFullyFilled(true);

        return result;
    }


    /**
     * 格式化价格到指定精度（使用计价货币的合约精度）
     */
    private BigDecimal formatPrice(BigDecimal price, String symbol) {
        if (price == null) {
            return BigDecimal.ZERO;
        }
        try {
            ConfigSymbol symbolConfig = configSymbolService.getConfigSymbol(symbol);
            if (symbolConfig != null && symbolConfig.getQuote() != null) {
                ConfigCoinSymbol coinConfig = configCoinSymbolService.getConfigCoinSymbol(symbolConfig.getQuote());
                if (coinConfig != null && coinConfig.getContractPrecision() != null) {
                    int precision = coinConfig.getContractPrecision();
                    return price.setScale(precision, RoundingMode.DOWN);
                }
            }
        } catch (Exception e) {
            log.warn("格式化价格失败，使用默认精度 - Symbol: {}, Price: {}", symbol, price, e);
        }
        // 默认精度8位
        return price.setScale(8, RoundingMode.DOWN);
    }

    /**
     * 格式化数量到指定精度（使用基础货币的合约精度）
     */
    private BigDecimal formatVolume(BigDecimal volume, String symbol) {
        if (volume == null) {
            return BigDecimal.ZERO;
        }
        try {
            ConfigSymbol symbolConfig = configSymbolService.getConfigSymbol(symbol);
            if (symbolConfig != null && symbolConfig.getBase() != null) {
                ConfigCoinSymbol coinConfig = configCoinSymbolService.getConfigCoinSymbol(symbolConfig.getBase());
                if (coinConfig != null && coinConfig.getContractPrecision() != null) {
                    int precision = coinConfig.getContractPrecision();
                    return volume.setScale(precision, RoundingMode.DOWN);
                }
            }
        } catch (Exception e) {
            log.warn("格式化数量失败，使用默认精度 - Symbol: {}, Volume: {}", symbol, volume, e);
        }
        // 默认精度8位
        return volume.setScale(8, RoundingMode.DOWN);
    }

}
