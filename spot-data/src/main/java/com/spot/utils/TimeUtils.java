package com.spot.utils;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * 时间工具类 - 统一使用UTC时间
 */
public class TimeUtils {
    
    /**
     * UTC时区
     */
    private static final ZoneId UTC_ZONE = ZoneId.of("UTC");
    
    /**
     * 获取当前UTC时间
     */
    public static LocalDateTime now() {
        return LocalDateTime.now(UTC_ZONE);
    }
    
    /**
     * 获取当前UTC时间的ZonedDateTime
     */
    public static ZonedDateTime nowZoned() {
        return ZonedDateTime.now(UTC_ZONE);
    }
    
    /**
     * 将LocalDateTime转换为UTC时间
     */
    public static LocalDateTime toUtc(LocalDateTime localDateTime) {
        if (localDateTime == null) {
            return null;
        }
        return localDateTime.atZone(ZoneId.systemDefault()).withZoneSameInstant(UTC_ZONE).toLocalDateTime();
    }
    
    /**
     * 将UTC时间转换为指定时区的LocalDateTime
     */
    public static LocalDateTime fromUtc(LocalDateTime utcDateTime, ZoneId targetZone) {
        if (utcDateTime == null) {
            return null;
        }
        return utcDateTime.atZone(UTC_ZONE).withZoneSameInstant(targetZone).toLocalDateTime();
    }
    
    /**
     * 获取当前UTC时间戳（毫秒）
     */
    public static long currentUtcTimestamp() {
        return nowZoned().toInstant().toEpochMilli();
    }
}
