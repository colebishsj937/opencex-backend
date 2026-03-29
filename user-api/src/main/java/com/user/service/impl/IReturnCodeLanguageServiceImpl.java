package com.user.service.impl;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.entity.ReturnCodeLanguage;
import com.user.mapper.ReturnCodeLanguageMapper;
import com.user.service.IReturnCodeLanguageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 返回编码多语言服务实现类（与 spot、futures 项目保持一致）
 */
@Slf4j
@Service
public class IReturnCodeLanguageServiceImpl extends ServiceImpl<ReturnCodeLanguageMapper, ReturnCodeLanguage>
        implements IReturnCodeLanguageService {

    /**
     * 内存缓存：code -> language -> message
     */
    private final Map<String, Map<String, String>> messageCache = new ConcurrentHashMap<>();

    /**
     * 默认语言（如果请求的语言不存在，使用默认语言）
     */
    private static final String DEFAULT_LANGUAGE = "en_US";

    @PostConstruct
    public void init() {
        loadAllToCache();
    }

    @Override
    public String getMessage(String code, String language) {
        if (code == null || code.trim().isEmpty()) {
            return null;
        }

        // 如果语言为空，使用默认语言
        if (language == null || language.trim().isEmpty()) {
            language = DEFAULT_LANGUAGE;
        }

        Map<String, String> languageMap = messageCache.get(code);
        if (languageMap == null || languageMap.isEmpty()) {
            log.debug("未找到编码对应的多语言数据: code={}", code);
            return null;
        }

        // 先尝试获取指定语言
        String message = languageMap.get(language);
        if (message != null) {
            return message;
        }

        // 如果指定语言不存在，尝试使用默认语言
        message = languageMap.get(DEFAULT_LANGUAGE);
        if (message != null) {
            return message;
        }

        // 如果默认语言也不存在，返回第一个可用的语言
        if (!languageMap.isEmpty()) {
            return languageMap.values().iterator().next();
        }

        return null;
    }

    @Override
    public void loadAllToCache() {
        try {
            log.info("开始加载返回编码多语言数据到内存...");

            // 清空缓存
            messageCache.clear();

            // 查询所有数据
            List<ReturnCodeLanguage> allLanguages = this.list(new LambdaQueryWrapper<>());

            if (allLanguages == null || allLanguages.isEmpty()) {
                log.warn("返回编码多语言数据为空");
                return;
            }

            // 解析并构建缓存
            for (ReturnCodeLanguage language : allLanguages) {
                String code = language.getCode();
                String context = language.getContext();

                if (code == null || code.trim().isEmpty() || context == null || context.trim().isEmpty()) {
                    log.warn("返回编码多语言数据不完整，跳过: id={}, code={}", language.getId(), code);
                    continue;
                }

                try {
                    // 解析JSON内容
                    JSONObject jsonObject = JSON.parseObject(context);
                    if (jsonObject == null || jsonObject.isEmpty()) {
                        log.warn("返回编码多语言JSON内容为空，跳过: code={}", code);
                        continue;
                    }

                    // 构建 language -> message 映射
                    Map<String, String> languageMap = new HashMap<>();
                    for (String key : jsonObject.keySet()) {
                        String value = jsonObject.getString(key);
                        if (value != null && !value.trim().isEmpty()) {
                            languageMap.put(key, value);
                        }
                    }

                    if (!languageMap.isEmpty()) {
                        messageCache.put(code, languageMap);
                        log.debug("加载返回编码多语言数据: code={}, languages={}", code, languageMap.keySet());
                    }
                } catch (Exception e) {
                    log.error("解析返回编码多语言JSON失败: code={}, context={}", code, context, e);
                }
            }

            log.info("返回编码多语言数据加载完成，共加载 {} 个编码", messageCache.size());
        } catch (Exception e) {
            log.error("加载返回编码多语言数据到内存失败", e);
        }
    }

    @Override
    public Map<String, Map<String, String>> getAllMessages() {
        return new HashMap<>(messageCache);
    }

    @Override
    public String getMessageFromDatabaseAndCache(String code, String language) {
        if (code == null || code.trim().isEmpty()) {
            return null;
        }

        // 如果语言为空，使用默认语言
        if (language == null || language.trim().isEmpty()) {
            language = DEFAULT_LANGUAGE;
        }

        // 先从缓存中查找
        Map<String, String> languageMap = messageCache.get(code);
        if (languageMap != null && !languageMap.isEmpty()) {
            // 先尝试获取指定语言
            String message = languageMap.get(language);
            if (message != null) {
                return message;
            }
            // 如果指定语言不存在，尝试使用默认语言
            message = languageMap.get(DEFAULT_LANGUAGE);
            if (message != null) {
                return message;
            }
            // 如果默认语言也不存在，返回第一个可用的语言
            if (!languageMap.isEmpty()) {
                return languageMap.values().iterator().next();
            }
        }

        // 缓存中不存在，从数据库查询
        try {
            LambdaQueryWrapper<ReturnCodeLanguage> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(ReturnCodeLanguage::getCode, code);
            ReturnCodeLanguage returnCodeLanguage = this.getOne(queryWrapper);

            if (returnCodeLanguage == null || returnCodeLanguage.getContext() == null || returnCodeLanguage.getContext().trim().isEmpty()) {
                return null;
            }

            // 解析JSON内容
            JSONObject jsonObject = JSON.parseObject(returnCodeLanguage.getContext());
            if (jsonObject == null || jsonObject.isEmpty()) {
                return null;
            }

            // 构建 language -> message 映射
            Map<String, String> newLanguageMap = new HashMap<>();
            for (String key : jsonObject.keySet()) {
                String value = jsonObject.getString(key);
                if (value != null && !value.trim().isEmpty()) {
                    newLanguageMap.put(key, value);
                }
            }

            if (!newLanguageMap.isEmpty()) {
                // 存入缓存
                messageCache.put(code, newLanguageMap);

                // 返回指定语言的消息
                String message = newLanguageMap.get(language);
                if (message != null) {
                    return message;
                }
                // 如果指定语言不存在，尝试使用默认语言
                message = newLanguageMap.get(DEFAULT_LANGUAGE);
                if (message != null) {
                    return message;
                }
                // 如果默认语言也不存在，返回第一个可用的语言
                if (!newLanguageMap.isEmpty()) {
                    return newLanguageMap.values().iterator().next();
                }
            }
        } catch (Exception e) {
            log.error("从数据库查询多语言消息失败: code={}, language={}", code, language, e);
        }

        return null;
    }

    /**
     * 根据编码和当前请求语言获取消息（兼容旧代码）
     * 
     * @param code 编码
     * @return 消息内容
     * @deprecated 推荐使用拦截器自动处理多语言，无需手动调用此方法
     */
    @Override
    @Deprecated
    public String getByCodeAndLangKey(String code) {
        // 使用默认语言
        return getMessage(code, DEFAULT_LANGUAGE);
    }
}
