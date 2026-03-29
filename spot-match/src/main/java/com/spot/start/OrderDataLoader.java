package com.spot.start;

import com.spot.config.MatchingEngine;
import com.spot.dto.mq.TradeResult;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.entity.ConfigSymbol;
import com.spot.entity.ExOrder;
import com.spot.enums.OrderStatus;
import com.spot.mq.MessageConsumerManager;
import com.spot.service.ConfigCoinSymbolService;
import com.spot.service.ConfigSymbolService;
import com.spot.service.ExOrderService;
import com.spot.service.NewMatchingEngine;
import com.spot.service.RedisLatestPriceService;
import com.spot.utils.Constant;
import com.spot.utils.JsonUtil;
import com.spot.utils.PriceCache;
import com.spot.utils.TimeUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * <p>
 * 订单数据加载器 - 项目启动时从数据库加载订单数据到内存
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Component
@Slf4j
public class OrderDataLoader implements CommandLineRunner {

    @Autowired
    private ConfigSymbolService configSymbolService;

    @Autowired
    private ConfigCoinSymbolService configCoinSymbolService;

    @Autowired
    private ExOrderService exOrderService;

    @Autowired
    private RedisLatestPriceService redisLatestPriceService;

    @Autowired
    private MatchingEngine matchingEngine;

    @Autowired
    private DefaultMQProducer mqProducer;

    @Autowired
    private MessageConsumerManager messageConsumerManager;

    @Autowired
    private com.spot.utils.MQQueueCleaner mqQueueCleaner;

    /**
     * 排队缓存Map（状态0,5的订单，按时间排序，不分买卖方向）
     * Key: symbol (例如: BTCUSDT, ETHUSDT)
     * Value: 订单列表（按创建时间升序，包含所有买卖方向）
     */
    private static final Map<String, List<ExOrder>> QUEUE_CACHE = new ConcurrentHashMap<>();

    /**
     * 订单状态常量
     */
    private static final List<Integer> ACTIVE_STATUSES = Arrays.asList(1, 3); // new, part_filled
    private static final List<Integer> QUEUE_STATUSES = Arrays.asList(0, 5); // init, pending_cancel

    @Override
    public void run(String... args) throws Exception {
        log.info("🚀 开始执行订单数据加载器初始化...");
        long startTime = System.currentTimeMillis();
        try {
            // 1. 获取所有开放交易的币对
            log.info("📋 步骤1: 获取所有开放交易的币对...");
            List<ConfigSymbol> openConfigSymbols = configSymbolService.getOpenSymbols();
            log.info("✅ 步骤1完成: 获取到 {} 个开放交易币对", openConfigSymbols.size());

            if (openConfigSymbols.isEmpty()) {
                log.warn("没有找到开放交易的币对，跳过订单数据加载");
                return;
            }

            // 1.5. 清理MQ队列历史消息（在加载数据前执行）
            log.info("📋 步骤1.5: 清理MQ队列历史消息...");
            List<String> openSymbols = openConfigSymbols.stream()
                    .map(ConfigSymbol::getSymbol)
                    .collect(Collectors.toList());
            mqQueueCleaner.directCleanMQQueues(openSymbols);
            log.info("✅ 步骤1.5完成: MQ队列清理完成");

            // 2. 加载币种配置到缓存
            log.info("📋 步骤2: 加载币种配置到缓存...");
            List<ConfigCoinSymbol> openCoinSymbols = configCoinSymbolService.getOpenCoinSymbols();
            log.info("✅ 步骤2完成: 加载了 {} 个币种配置", openCoinSymbols.size());

            // 直接将所有币种配置加载到 Constant 缓存中
            for (ConfigCoinSymbol coinSymbol : openCoinSymbols) {
                if (coinSymbol != null && coinSymbol.getCoinSymbol() != null) {
                    Constant.COIN_SYMBOL_CONFIG_CACHE.put(coinSymbol.getCoinSymbol(), coinSymbol);
                }
            }
            log.info("✅ 步骤2完成: 已将 {} 个币种配置加载到缓存", openCoinSymbols.size());

            // 3. 加载交易对配置到缓存
            log.info("📋 步骤3: 加载交易对配置到缓存...");
            // 直接将所有交易对配置加载到 Constant 缓存中
            for (ConfigSymbol configSymbol : openConfigSymbols) {
                if (configSymbol != null && configSymbol.getSymbol() != null) {
                    Constant.SYMBOL_CONFIG_CACHE.put(configSymbol.getSymbol(), configSymbol);
                }
            }
            log.info("✅ 步骤3完成: 已将 {} 个交易对配置加载到缓存", openConfigSymbols.size());

            // 4. 从数据库加载订单数据
            log.info("📋 步骤4: 从数据库加载订单数据，共 {} 个交易对...", openSymbols.size());
            int totalOrdersLoaded = 0;
            for (String symbol : openSymbols) {
                try {
                    // 查询指定状态的订单数据
                    List<Integer> allStatusCodes = new ArrayList<>();
                    allStatusCodes.addAll(ACTIVE_STATUSES);
                    allStatusCodes.addAll(QUEUE_STATUSES);

                    List<ExOrder> orders = exOrderService.getOrdersBySymbolAndStatuses(symbol, allStatusCodes);

                    if (!orders.isEmpty()) {
                        totalOrdersLoaded += orders.size();
                        // 按状态分组处理
                        loadActiveOrders(symbol, orders);
                        loadQueueOrders(symbol, orders);
                        log.debug("✅ 交易对 [{}] 加载完成: {} 条订单", symbol, orders.size());
                    }
                } catch (Exception e) {
                    log.error("加载交易对 [{}] 的订单数据时发生错误，跳过该交易对", symbol, e);
                }
            }
            log.info("✅ 步骤4完成: 共加载 {} 条订单数据", totalOrdersLoaded);

            // 5. 为新匹配引擎的交易对从Redis获取最新价格
            log.info("📋 步骤5: 从Redis初始化最新价格...");
            initLatestPricesFromRedis(openConfigSymbols);
            log.info("✅ 步骤5完成: Redis价格初始化完成");
            
            // 6. 多线程处理排队序列中的数据（执行匹配流程）
            log.info("📋 步骤6: 多线程处理排队订单（最多等待30分钟）...");
            processQueueOrdersAfterInitMultiThread();
            QUEUE_CACHE.clear();
            log.info("✅ 步骤6完成: 排队订单处理完成");

            // 7. 等待所有排队订单处理完成后，创建MQ消费者
            log.info("📋 步骤7: 创建MQ消费者...");
            createMQConsumers(openSymbols);
            log.info("✅ 步骤7完成: MQ消费者创建完成");

            long endTime = System.currentTimeMillis();
            long duration = (endTime - startTime) / 1000;
            log.info("🎉 订单数据加载器初始化完成！总耗时: {} 秒", duration);

        } catch (Exception e) {
            long endTime = System.currentTimeMillis();
            long duration = (endTime - startTime) / 1000;
            log.error("❌ 加载订单数据时发生严重错误，已耗时: {} 秒", duration, e);
            throw e;
        }
    }

    /**
     * 加载活跃订单（状态1,3）到新引擎缓存
     */
    private void loadActiveOrders(String symbol, List<ExOrder> allOrders) {
        List<ExOrder> activeOrders = allOrders.stream()
                .filter(order -> ACTIVE_STATUSES.contains(order.getStatus()) && order.getSide() != null)
                .collect(Collectors.toList());

        if (activeOrders.isEmpty()) {
            return;
        }

        // 直接加载到新引擎缓存
        loadToNewEngineCache(symbol, activeOrders);
    }

    /**
     * 加载订单到新引擎缓存 (NEW_ENGINE_CACHE)
     * 数据已在SQL中排序，直接按买卖方向分组即可
     */
    private void loadToNewEngineCache(String symbol, List<ExOrder> activeOrders) {
        // 按买卖方向分组
        Map<String, List<ExOrder>> groupedOrders = activeOrders.stream()
                .collect(Collectors.groupingBy(order -> symbol + "_" + order.getSide()));

        // 数据已在SQL中排序，直接放入新引擎缓存
        groupedOrders.forEach((key, orders) -> {
            // 新引擎缓存使用 CopyOnWriteArrayList
            try {
                com.spot.service.NewMatchingEngine.getNewEngineCache().put(key,
                        new java.util.concurrent.CopyOnWriteArrayList<>(orders));
                log.info("🚀 新引擎缓存 [{}]: {} 条，已在SQL中排序", key, orders.size());
            } catch (Exception e) {
                log.warn("加载新引擎缓存失败 - Key: {}, Error: {}", key, e.getMessage());
            }
        });
    }

    /**
     * 加载排队订单（状态0,5）到QUEUE_CACHE
     * 按时间升序（时间从小到大），不区分买卖方向
     */
    private void loadQueueOrders(String symbol, List<ExOrder> allOrders) {
        List<ExOrder> queueOrders = allOrders.stream()
                .filter(order -> QUEUE_STATUSES.contains(order.getStatus()))
                .collect(Collectors.toList());

        if (!queueOrders.isEmpty()) {
            // 按创建时间升序排序（时间从小到大），不区分买卖方向
            queueOrders.sort((o1, o2) -> {
                if (o1.getCtime() == null && o2.getCtime() == null) return 0;
                if (o1.getCtime() == null) return 1;
                if (o2.getCtime() == null) return -1;
                return o1.getCtime().compareTo(o2.getCtime());
            });

            // 排队缓存也使用 CopyOnWriteArrayList 避免并发问题
            QUEUE_CACHE.put(symbol, new java.util.concurrent.CopyOnWriteArrayList<>(queueOrders));
        }
    }

    /**
     * 清空所有缓存
     */
    public static void clearCache() {
        QUEUE_CACHE.clear();
    }

    /**
     * 从Redis初始化所有交易对的最新价格
     * 从 BINANCE:{KLINE:0:0}:交易对:1MIN 获取最新收盘价
     *
     * @param openConfigSymbols 开放的交易对配置列表
     */
    private void initLatestPricesFromRedis(List<ConfigSymbol> openConfigSymbols) {
        if (openConfigSymbols == null || openConfigSymbols.isEmpty()) {
            log.warn("没有开放的交易对，跳过Redis价格初始化");
            return;
        }

        log.info("🔥 开始从Redis初始化所有交易对的最新价格...");
        long startTime = System.currentTimeMillis();

        try {
            // 1. 测试Redis连接
            boolean redisConnected = redisLatestPriceService.testConnection();
            if (!redisConnected) {
                log.error("❌ Redis连接失败，跳过价格初始化");
                return;
            }

            // 2. 获取所有开放的交易对符号
            List<String> allSymbols = openConfigSymbols.stream()
                    .map(ConfigSymbol::getSymbol)
                    .collect(Collectors.toList());

            log.info("📋 需要从Redis获取价格的交易对: {} 个", allSymbols.size());
            if (allSymbols.size() <= 10) {
                log.info("🔍 交易对列表: {}", allSymbols);
            } else {
                log.info("🔍 交易对列表 (前10个): {}...", allSymbols.subList(0, 10));
            }

            // 3. 批量从Redis获取最新价格 (BINANCE:{KLINE:0:0}:symbol:1MIN)
            Map<String, java.math.BigDecimal> priceMap = redisLatestPriceService.batchGetLatestPrices(allSymbols);

            int successCount = 0;
            int failureCount = 0;

            // 4. 将价格存入PriceCache
            for (String symbol : allSymbols) {
                java.math.BigDecimal price = priceMap.get(symbol);
                if (price != null) {
                    PriceCache.updatePrice(symbol, price);
                    successCount++;
                } else {
                    log.warn("⚠️ 交易对 {} 未能从Redis获取到价格", symbol);
                    failureCount++;
                }
            }

            long endTime = System.currentTimeMillis();
            long duration = endTime - startTime;

            if (successCount > 0) {
                log.info("🎉 Redis价格初始化完成! 成功: {} 个, 失败: {} 个, 总计: {} 个, 耗时: {}ms",
                        successCount, failureCount, allSymbols.size(), duration);
            } else {
                log.warn("⚠️ Redis价格初始化完成但无成功获取，失败: {} 个, 总计: {} 个, 耗时: {}ms",
                        failureCount, allSymbols.size(), duration);
            }

            // 5. 打印当前价格缓存状态
            log.info("💰 当前价格缓存状态: {} 个交易对有价格数据", PriceCache.getCacheSize());

        } catch (Exception e) {
            log.error("❌ 从Redis初始化最新价格时发生错误", e);
            // 注意：价格获取失败不应该影响应用启动，所以这里不抛出异常
            log.warn("⚠️ Redis价格初始化失败，匹配引擎将在接收到价格消息后开始工作");
        }
    }

    /**
     * 多线程版本的排队订单处理
     */
    private void processQueueOrdersAfterInitMultiThread() {
        if (QUEUE_CACHE.isEmpty()) {
            log.info("排队缓存为空，跳过排队订单处理");
            return;
        }

        log.info("🔥 开始多线程处理排队订单，共 {} 个交易对", QUEUE_CACHE.size());
        long startTime = System.currentTimeMillis();

        try {
            // 创建线程池，线程数量根据交易对数量和CPU核心数调整
            int availableProcessors = Runtime.getRuntime().availableProcessors();
            int threadPoolSize = Math.min(QUEUE_CACHE.size(), Math.max(2, availableProcessors));
            ExecutorService executorService = Executors.newFixedThreadPool(threadPoolSize);

            // 使用CountDownLatch等待所有线程完成
            CountDownLatch latch = new CountDownLatch(QUEUE_CACHE.size());

            // 统计信息（线程安全）
            final int[] totalProcessedCount = {0};
            final int[] totalMatchedCount = {0};

            // 为每个交易对创建处理任务
            for (Map.Entry<String, List<ExOrder>> entry : QUEUE_CACHE.entrySet()) {
                final String symbol = entry.getKey();
                final List<ExOrder> queueOrders = entry.getValue();

                executorService.submit(() -> {
                    try {
                        if (queueOrders == null || queueOrders.isEmpty()) {
                            return;
                        }

                        int symbolProcessedCount = 0;
                        int symbolMatchedCount = 0;
                        int symbolCancelledCount = 0;

                        // 创建副本以避免并发修改异常
                        List<ExOrder> ordersToProcess = new ArrayList<>(queueOrders);

                        for (ExOrder order : ordersToProcess) {
                            try {
                                symbolProcessedCount++;

                                if (order.getStatus() != null && order.getStatus().equals(OrderStatus.INIT.getCode())) {
                                    // status = INIT: 初始化订单，进行匹配处理
                                    if (matchingEngine != null && matchingEngine.canProcess(order)) {
                                       TradeResult tradeResult = matchingEngine.processInitOrder(order);
                                        if (tradeResult.isMatched()) {
                                            symbolMatchedCount++;
                                        }
                                    }
                                } else if (order.getStatus() != null && order.getStatus().equals(OrderStatus.PENDING_CANCEL.getCode())) {
                                    // status = PENDING_CANCEL: 撤单中订单，执行撤单处理
                                    processCancelOrder(symbol, order);
                                    symbolCancelledCount++;
                                }
                            } catch (Exception e) {
                                log.error("处理排队订单异常 - OrderId: {}, Symbol: {}, Status: {}",
                                        order.getId(), symbol, order.getStatus(), e);
                            }
                        }

                        log.info("✅ 排队订单处理完成 - Symbol: {}, 处理: {}, 成交: {}, 撤单: {}",
                                symbol, symbolProcessedCount, symbolMatchedCount, symbolCancelledCount);

                        // 更新全局统计（线程安全）
                        synchronized (totalProcessedCount) {
                            totalProcessedCount[0] += symbolProcessedCount;
                            totalMatchedCount[0] += symbolMatchedCount;
                        }

                    } catch (Exception e) {
                        log.error("处理交易对 [{}] 的排队订单时发生严重错误", symbol, e);
                    } finally {
                        latch.countDown();
                    }
                });
            }

            // 等待所有任务完成（最多30分钟）
            boolean completed = latch.await(30, TimeUnit.MINUTES);

            if (!completed) {
                log.warn("⚠️ 排队订单处理超时（30分钟），已完成: {}/{} 个交易对，总处理: {} 条，成功撮合: {} 条",
                        QUEUE_CACHE.size() - latch.getCount(), QUEUE_CACHE.size(),
                        totalProcessedCount[0], totalMatchedCount[0]);
            } else {
                long endTime = System.currentTimeMillis();
                long duration = (endTime - startTime) / 1000;
                log.info("✅ 排队订单处理完成! 总处理: {} 条，成功撮合: {} 条，耗时: {} 秒",
                        totalProcessedCount[0], totalMatchedCount[0], duration);
            }

            // 关闭线程池
            executorService.shutdown();
            try {
                if (!executorService.awaitTermination(5, TimeUnit.SECONDS)) {
                    log.warn("线程池未能在5秒内正常关闭，强制关闭");
                    executorService.shutdownNow();
                }
            } catch (InterruptedException e) {
                log.warn("等待线程池关闭时被中断");
                executorService.shutdownNow();
                Thread.currentThread().interrupt();
            }

        } catch (Exception e) {
            log.error("多线程处理排队订单时发生严重错误", e);
        }
    }

    /**
     * 为开放的交易对创建MQ消费者
     *
     * @param openSymbols 开放的交易对列表
     */
    private void createMQConsumers(List<String> openSymbols) {
        if (openSymbols == null || openSymbols.isEmpty()) {
            log.warn("没有开放的交易对，跳过MQ消费者创建");
            return;
        }

        try {
            log.info("🔥 开始为 {} 个交易对创建MQ消费者: {}", openSymbols.size(), 
                    openSymbols.size() <= 10 ? openSymbols : openSymbols.subList(0, Math.min(10, openSymbols.size())));

            // 创建交易撮合MQ消费者
            int successCount = messageConsumerManager.createConsumersForSymbols(openSymbols);
            log.info("✅ 交易撮合MQ消费者创建完成！成功创建 {}/{} 个消费者", successCount, openSymbols.size());

            // 创建价格更新MQ消费者
            boolean priceConsumerSuccess = messageConsumerManager.createPriceConsumer();
            if (priceConsumerSuccess) {
                log.info("✅ 价格更新MQ消费者创建成功");
            } else {
                log.warn("❌ 价格更新MQ消费者创建失败");
            }

            // 打印消费者状态
            log.info("📊 MQ消费者状态: {}", messageConsumerManager.getConsumerStatus());

        } catch (Exception e) {
            log.error("创建MQ消费者时发生错误", e);
            // 注意：MQ消费者创建失败不应该影响应用启动，所以这里不抛出异常
        }
    }

    /**
     * 处理撤单订单（状态5：pending_cancel）
     *
     * @param symbol 交易对
     * @param order  待撤单的订单
     */
    private void processCancelOrder(String symbol, ExOrder order) {
        try {
            log.info("开始处理撤单 - Symbol: {}, OrderId: {}, Side: {}, Price: {}, Volume: {}",
                    symbol, order.getId(), order.getSide(), order.getPrice(), order.getVolume());

            // 1. 更新订单状态为已撤单
            order.setStatus(OrderStatus.CANCELED.getCode());
            order.setMtime(TimeUtils.now());

            // 2. 从活跃订单缓存中移除（如果存在的话）
            removeOrderFromCache(order);

            // 3. 发送撤单结果到MQ
            sendCancelResultToMQ(symbol, order);

        } catch (Exception e) {
            log.error("处理撤单失败 - Symbol: {}, OrderId: {}", symbol, order.getId(), e);
            throw e; // 重新抛出异常，让上层处理
        }
    }

    /**
     * 从缓存中移除订单（仅从新引擎缓存）
     *
     * @param order 订单
     */
    private void removeOrderFromCache(ExOrder order) {
        // 检查订单对象是否为null
        if (order == null) {
            log.warn("尝试移除null订单，跳过处理");
            return;
        }

        // 检查订单ID是否为null
        if (order.getId() == null) {
            log.warn("订单ID为null，无法从缓存中移除 - Symbol: {}, Side: {}",
                    order.getSymbol(), order.getSide());
            return;
        }

        // 检查订单交易对和方向是否为null
        if (order.getSymbol() == null || order.getSide() == null) {
            log.warn("订单交易对或方向为null，无法从缓存中移除 - OrderId: {}, Symbol: {}, Side: {}",
                    order.getId(), order.getSymbol(), order.getSide());
            return;
        }

        try {
            String key = order.getSymbol().toUpperCase() + "_" + order.getSide();

            // 从新引擎缓存中移除
            java.util.concurrent.ConcurrentHashMap<String, List<ExOrder>> newEngineCache = NewMatchingEngine.getNewEngineCache();
            List<ExOrder> newEngineOrders = newEngineCache.get(key);
            if (newEngineOrders != null) {
                boolean removed = newEngineOrders.removeIf(o -> {
                    try {
                        if (o == null || o.getId() == null) {
                            return false;
                        }
                        return java.util.Objects.equals(o.getId(), order.getId());
                    } catch (Exception e) {
                        log.error("从新引擎缓存比较订单ID时发生错误 - o.getId(): {}, order.getId(): {}",
                                o != null ? o.getId() : "null", order.getId(), e);
                        return false;
                    }
                });
                if (removed) {
                    log.debug("从新引擎缓存中移除订单 - OrderId: {}, Key: {}", order.getId(), key);
                }
            }
        } catch (Exception e) {
            log.error("从缓存中移除订单时发生错误 - OrderId: {}, Symbol: {}, Side: {}",
                    order.getId(), order.getSymbol(), order.getSide(), e);
        }
    }

    /**
     * 发送撤单结果到MQ
     *
     * @param symbol        交易对
     * @param canceledOrder 被撤销的订单
     */
    private void sendCancelResultToMQ(String symbol, ExOrder canceledOrder) {
        if (symbol == null || canceledOrder == null) {
            return;
        }

        try {
            // 创建撤单结果，将被撤销的订单放到takerOrder中
            TradeResult cancelResult = TradeResult.createCancelResult(canceledOrder);

            // 生成唯一的消息ID（用于幂等处理）
            String messageId = generateMessageId(cancelResult);
            cancelResult.setMessageId(messageId);

            // 构建Topic名称
            String topic = Constant.MQ_TOPIC_TRADE_PREFIX + symbol.toUpperCase();

            // 序列化撤单结果
            String jsonContent = JsonUtil.toJson(cancelResult);
            if (jsonContent == null) {
                log.error("撤单结果序列化失败 - Symbol: {}", symbol);
                return;
            }

            // 创建消息
            Message message = new Message(
                    topic,
                    "CANCEL_RESULT", // tag区分撤单结果
                    jsonContent.getBytes(StandardCharsets.UTF_8)
            );

            // 设置消息属性
            message.putUserProperty("symbol", symbol);
            message.putUserProperty("messageId", messageId); // 消息ID用于幂等处理
            message.putUserProperty("orderId", String.valueOf(canceledOrder.getId()));
            message.putUserProperty("canceled", "true");
            message.putUserProperty("side", canceledOrder.getSide());
            if (canceledOrder.getPrice() != null) {
                message.putUserProperty("price", canceledOrder.getPrice().toPlainString());
            }
            if (canceledOrder.getVolume() != null) {
                message.putUserProperty("volume", canceledOrder.getVolume().toPlainString());
            }

            // 发送消息
            SendResult sendResult = mqProducer.send(message);

            if (SendStatus.SEND_OK.equals(sendResult.getSendStatus())) {
                log.info("📤 撤单结果发送成功 - Symbol: {}, OrderId: {}, MessageId: {}, RocketMQMsgId: {}",
                        symbol, canceledOrder.getId(), messageId, sendResult.getMsgId());
            } else {
                log.warn("⚠️ 撤单结果发送失败 - Symbol: {}, Topic: {}, SendStatus: {}",
                        symbol, topic, sendResult.getSendStatus());
            }

        } catch (Exception e) {
            log.error("发送撤单结果到MQ时发生错误 - Symbol: {}, OrderId: {}",
                    symbol, canceledOrder.getId(), e);
            // 注意：MQ发送失败不应该影响撤单流程，所以这里只记录日志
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
        sb.append("_").append(java.util.UUID.randomUUID().toString().replace("-", "").substring(0, 8));
        
        return sb.toString();
    }
}
