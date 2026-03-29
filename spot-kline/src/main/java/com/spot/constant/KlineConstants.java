package com.spot.constant;

import java.util.HashMap;
import java.util.Map;

/**
 * K线常量
 * 
 * @author system
 * @date 2026-01-28
 */
public class KlineConstants {
    
    /**
     * K线时间间隔
     */
    public static final String[] KLINE_PERIODS = {
        "1m", "3m", "5m", "15m", "30m",
        "1h", "2h", "4h", "6h", "8h", "12h",
        "1d", "3d", "1w", "1M"
    };
    
    /**
     * K线时间间隔映射（币安 -> 平台）
     */
    public static final Map<String, String> KLINE_PERIOD_MAP = new HashMap<String, String>() {{
        put("1m", "1MIN");
        put("3m", "3MIN");
        put("5m", "5MIN");
        put("15m", "15MIN");
        put("30m", "30MIN");
        put("1h", "1HOUR");
        put("2h", "2HOUR");
        put("4h", "4HOUR");
        put("6h", "6HOUR");
        put("8h", "8HOUR");
        put("12h", "12HOUR");
        put("1d", "1DAY");
        put("3d", "3DAY");
        put("1w", "1WEEK");
        put("1M", "1MONTH");
    }};
    
    /**
     * Redis Key 前缀
     */
    public static final String REDIS_KEY_PREFIX = "BINANCE:";
    public static final String REDIS_KLINE_PREFIX = REDIS_KEY_PREFIX + "{KLINE:0:0}:";
    public static final String REDIS_DEPTH_PREFIX = "ExchangeNew2:depth:";
    public static final String REDIS_TRADE_PREFIX = "ExchangeNew2:trade:";
    public static final String REDIS_TICKER_PREFIX = "ExchangeNew2:ticker:";
    public static final String REDIS_LONG_TIME_TICKER_PREFIX = "ExchangeNew2:longTimeTicker:";
    public static final String REDIS_DATA_PREFIX = REDIS_KEY_PREFIX + "{LIST}:DATA";
}

