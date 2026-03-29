package com.spot.utils;

import com.alibaba.fastjson.JSON;
import lombok.extern.slf4j.Slf4j;

/**
 * JSON工具类 - 基于阿里巴巴FastJSON
 */
@Slf4j
public class JsonUtil {

    /**
     * 对象转JSON字符串
     */
    public static String toJson(Object object) {
        if (object == null) {
            return null;
        }
        
        try {
            return JSON.toJSONString(object);
        } catch (Exception e) {
            log.error("对象序列化为JSON失败 - Object: {}", object.getClass().getSimpleName(), e);
            return null;
        }
    }

    /**
     * JSON字符串转对象
     */
    public static <T> T fromJson(String json, Class<T> clazz) {
        if (json == null || json.trim().isEmpty()) {
            log.warn("JSON字符串为空，无法反序列化");
            return null;
        }
        
        if (clazz == null) {
            log.error("目标类型为null，无法反序列化");
            return null;
        }
        
        try {
            return JSON.parseObject(json, clazz);
        } catch (Exception e) {
            log.error("JSON反序列化失败 - JSON: {}, TargetType: {}", json, clazz.getSimpleName(), e);
            return null;
        }
    }

    /**
     * JSON字符串转对象（带默认值）
     */
    public static <T> T fromJson(String json, Class<T> clazz, T defaultValue) {
        T result = fromJson(json, clazz);
        return result != null ? result : defaultValue;
    }

    /**
     * 检查字符串是否为有效JSON
     */
    public static boolean isValidJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return false;
        }
        
        try {
            JSON.parse(json);
            return true;
        } catch (Exception e) {
            return false;
        }
    }
}
