package com.spot.constant;

import java.util.HashMap;
import java.util.Map;

/**
 * K线周期常量
 * 
 * @author system
 * @date 2026-01-28
 */
public class PeriodConstants {
    
    /**
     * 币安周期 -> Flutter周期映射
     */
    public static final Map<String, String> KLINE_TO_PERIOD_FLUTTER = new HashMap<String, String>() {{
        put("1m", "1min");
        put("3m", "3min");
        put("5m", "5min");
        put("15m", "15min");
        put("30m", "30min");
        put("1h", "60min");
        put("2h", "2h");
        put("4h", "4h");
        put("6h", "6h");
        put("8h", "8h");
        put("12h", "12h");
        put("1d", "1day");
        put("3d", "3day");
        put("1w", "1week");
        put("1M", "1month");
    }};
    
    /**
     * Flutter周期 -> 数据库周期映射
     */
    public static final Map<String, String> FLUTTER_KLINE_TO_DB_PERIOD = new HashMap<String, String>() {{
        put("1min", "1MIN");
        put("3min", "3MIN");
        put("5min", "5MIN");
        put("15min", "15MIN");
        put("30min", "30MIN");
        put("60min", "1HOUR");
        put("2h", "2HOUR");
        put("4h", "4HOUR");
        put("6h", "6HOUR");
        put("8h", "8HOUR");
        put("12h", "12HOUR");
        put("1day", "1DAY");
        put("3day", "3DAY");
        put("1week", "1WEEK");
        put("1month", "1MONTH");
    }};
}

