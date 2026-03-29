package com.spot.utils;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.spot.service.DictionaryService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.PostConstruct;

/**
 * 通用配置key-value获取工具类
 * 支持三级缓存：内存缓存 -> Redis缓存 -> 数据库
 */
@Component
@Slf4j
public class ConfigUtils {

    @Autowired
    private DictionaryService dictionaryService;

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    private static ConfigUtils configUtils;

    @PostConstruct
    public void init() {
        log.info("init: ConfigUtils");
        configUtils = this;
        configUtils.dictionaryService = this.dictionaryService;
        configUtils.redisTemplate = this.redisTemplate;
    }

    /**
     * 根据key获取字符串value，如果获取内容为空则返回指定默认值
     *
     * @param key          配置键
     * @param defaultValue 默认值
     * @return 配置值
     */
    public static String getStringByKey(String key, String defaultValue) {
        String value = getStringByKey(key);
        return StringUtils.isBlank(value) ? defaultValue : value;
    }

    /**
     * 根据key获取字符串value
     * 三级缓存策略：内存缓存 -> Redis缓存 -> 数据库
     *
     * @param key 配置键
     * @return 配置值
     */
    public static String getStringByKey(String key) {
        if (StringUtils.isBlank(key)) {
            log.error("getStringByKey key is null");
            return null;
        }

        if (configUtils == null || configUtils.dictionaryService == null) {
            log.warn("ConfigUtils not initialized, returning null for key: {}", key);
            return null;
        }

        // 1. 先读内存缓存（30分钟）
        String value = Constant.CONFIG_KV_STORE_CACHE.getIfPresent(key);
        if (StringUtils.isNotBlank(value)) {
            return value;
        }

        // 2. 内存缓存未命中，读取Redis（如果Redis可用）
        if (configUtils.redisTemplate != null) {
            try {
                value = configUtils.redisTemplate.opsForValue().get(key);
                if (StringUtils.isNotBlank(value)) {
                    // 写入内存缓存
                    Constant.CONFIG_KV_STORE_CACHE.put(key, value);
                    return value;
                }
            } catch (Exception e) {
                log.warn("读取Redis配置失败，key: {}, error: {}", key, e.getMessage());
            }
        }

        // 3. Redis未命中，读取数据库
        value = configUtils.dictionaryService.getValueByCode(key);
        if (StringUtils.isNotBlank(value)) {
            // 同时写入内存缓存和Redis
            Constant.CONFIG_KV_STORE_CACHE.put(key, value);
            if (configUtils.redisTemplate != null) {
                try {
                    configUtils.redisTemplate.opsForValue().set(key, value);
                } catch (Exception e) {
                    log.warn("写入Redis配置失败，key: {}, error: {}", key, e.getMessage());
                }
            }
        }

        return value;
    }

    /**
     * 获取json格式value
     *
     * @param key 配置键
     * @return JSON对象，如果配置不存在或格式错误返回null
     */
    public static JSONObject getJsonByKey(String key) {
        try {
            String value = getStringByKey(key);
            if (value == null || value.trim().isEmpty()) {
                return null;
            }
            value = value.trim();
            return JSON.parseObject(value);
        } catch (Exception e) {
            log.error("getJsonByKey 未知错误: key={}, error={}", key, e.getMessage(), e);
            return null;
        }
    }
}
