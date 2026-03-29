package com.spot.utils;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.entity.ConfigSymbol;

import java.util.concurrent.TimeUnit;

public class Constant {
    /**
     * 交易对配置缓存 - 按交易对缓存，30分钟过期
     */
    public static final Cache<String, ConfigSymbol> SYMBOL_CONFIG_CACHE = Caffeine.newBuilder()
            .expireAfterWrite(30, TimeUnit.MINUTES)
            .build();

    /**
     * 币种配置缓存 - 按币种缓存
     */
    public static final Cache<String, ConfigCoinSymbol> COIN_SYMBOL_CONFIG_CACHE = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .build();

    // ==================== MQ 队列相关常量 ====================

    /**
     * 交易结果队列前缀
     */
    public static final String MQ_TOPIC_TRADE_PREFIX = "SPOT_TRADE_";

    /**
     * 价格更新队列主题
     */
    public static final String MQ_TOPIC_PRICE = "SPOT_NEW_PRICE";

    /**
     * 重试队列前缀
     */
    public static final String MQ_RETRY_TOPIC_PREFIX = "%RETRY%";

    /**
     * 订单匹配消费者组前缀
     */
    public static final String MQ_CONSUMER_GROUP_MATCH_PREFIX = "spot-match-group_";

    /**
     * 交易结果消费者组前缀
     */
    public static final String MQ_CONSUMER_GROUP_TRADE_PREFIX = "spot-trade-group_";

    /**
     * 价格更新消费者组
     */
    public static final String MQ_CONSUMER_GROUP_PRICE = "spot-match-price-group";

    // ==================== MQ 队列清理器相关常量 ====================

    /**
     * 订单清理器消费者组后缀
     */
    public static final String MQ_CLEANER_ORDER_SUFFIX = "spot-order-direct-cleaner";

    /**
     * 交易清理器消费者组后缀
     */
    public static final String MQ_CLEANER_TRADE_SUFFIX = "spot-trade-direct-cleaner";

    /**
     * 价格清理器消费者组后缀
     */
    public static final String MQ_CLEANER_PRICE_SUFFIX = "spot-price-direct-cleaner";

    /**
     * 价格重试清理器消费者组后缀
     */
    public static final String MQ_CLEANER_PRICE_RETRY_SUFFIX = "spot-price-retry-direct-cleaner";

    /**
     * 订单重试清理器消费者组后缀
     */
    public static final String MQ_CLEANER_ORDER_RETRY_SUFFIX = "spot-order-retry-direct-cleaner";

    /**
     * 交易重试清理器消费者组后缀
     */
    public static final String MQ_CLEANER_TRADE_RETRY_SUFFIX = "spot-trade-retry-direct-cleaner";

    /**
     * 队列清理等待时间（毫秒）- 确保消费位点已设置
     */
    public static final long MQ_CLEANER_WAIT_TIME_MS = 100L;

}
