package com.spot.utils;

/**
 * Data工具类
 * 
 * @author system
 * @date 2026-01-20
 */
public class DataUtils {

    /**
     * 示例方法
     */
    public static String format(String str) {
        if (str == null || str.isEmpty()) {
            return "";
        }
        return str.trim();
    }

    /**
     * 示例方法
     */
    public static boolean isEmpty(String str) {
        return str == null || str.isEmpty();
    }
}

