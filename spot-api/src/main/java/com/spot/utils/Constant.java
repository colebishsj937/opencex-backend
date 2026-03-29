package com.spot.utils;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.entity.ConfigSymbol;

import java.math.BigDecimal;
import java.util.concurrent.TimeUnit;

/**
 * 常量类 - 包含缓存和常量定义
 */
public class Constant {
    /**
     * 交易对配置缓存 - 按交易对缓存，30分钟过期
     */
    public static final Cache<String, ConfigSymbol> SYMBOL_CONFIG_CACHE = Caffeine.newBuilder()
            .expireAfterWrite(30, TimeUnit.MINUTES)
            .build();

    /**
     * 币种配置缓存 - 按币种缓存，30分钟过期
     */
    public static final Cache<String, ConfigCoinSymbol> COIN_SYMBOL_CONFIG_CACHE = Caffeine.newBuilder()
            .expireAfterWrite(30, TimeUnit.MINUTES)
            .build();

    /**
     * 汇率映射缓存 - 存储汇率映射数据，过期时间20分钟
     */
    public static final Cache<String, String> RATE_MAP_CACHE = Caffeine.newBuilder()
            .expireAfterWrite(20, TimeUnit.MINUTES)
            .build();

    /**
     * 汇率映射缓存键
     */
    public static final String RATE_MAP_KEY = "rate_map";

    /**
     * 字典表缓存
     */
    public static final Cache<String, String> CONFIG_KV_STORE_CACHE = Caffeine.newBuilder()
            .expireAfterWrite(30, TimeUnit.MINUTES)
            .build();

    /**
     * 账户资产汇率缓存 - 5秒过期
     */
    public static final Cache<String, BigDecimal> ACCOUNT_ASSET_RATE_CACHE = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.SECONDS)
            .build();

    /**
     * USDT币种符号
     */
    public static final String COIN_SYMBOL_USDT = "USDT";

    /**
     * Redis ticker key格式
     */
    public static final String REDIS_TICKER_KEY_FORMAT = "ExchangeNew2:ticker:%s";

    /**
     * JSON ticker数据中的close字段名
     */
    public static final String TICKER_CLOSE_FIELD = "close";

    /**
     * 默认精度（当币种配置中未找到精度时使用）
     */
    public static final int DEFAULT_PRECISION = 8;

    /**
     * 账户流水来源 - 订单系统
     */
    public static final String ACCOUNT_RECORD_SOURCE_EX_ORDER = "ex_order";

    /**
     * 账户流水来源 - 内部转账
     */
    public static final String ACCOUNT_RECORD_SOURCE_INNER_TRANSFER = "exchange_inner_transfer";

    /**
     * 账户流水来源 - 账户划转
     */
    public static final String ACCOUNT_RECORD_SOURCE_ACCOUNT_TRANSFER = "exchange.account";

    /**
     * 账户流水来源 - 提现记录
     */
    public static final String ACCOUNT_RECORD_SOURCE_WITHDRAW = "transaction_withdraw_crypto";

    /**
     * API 成功响应码
     */
    public static final String API_SUCCESS_CODE = "0";

    /**
     * Udun API 成功响应码
     */
    public static final int UDUN_SUCCESS_CODE = 200;

    /**
     * 十六进制字符长度（用于地址哈希生成）
     */
    public static final int HEX_CHAR_LENGTH = 1;
}
