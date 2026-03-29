package com.spot.utils;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.spot.entity.ConfigSymbol;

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
     * 账户流水来源 - 订单系统
     */
    public static final String ACCOUNT_RECORD_SOURCE_EX_ORDER = "ex_order";
}
