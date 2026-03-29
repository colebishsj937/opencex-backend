package com.spot.utils;

import com.spot.service.IReturnCodeLanguageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

/**
 * 多语言工具类
 */
@Slf4j
@Component
public class MultiLanguageUtil {

    private static IReturnCodeLanguageService returnCodeLanguageService;


    /**
     * 语言参数名（可以从请求头或参数中获取）
     */
    private static final String LANGUAGE_HEADER = "exchange-language";
    private static final String LANGUAGE_PARAM = "lang";
    /**
     * 默认语言
     */
    private static final String DEFAULT_LANGUAGE = "en_US";
    @Autowired
    public void setReturnCodeLanguageService(IReturnCodeLanguageService returnCodeLanguageService) {
        MultiLanguageUtil.returnCodeLanguageService = returnCodeLanguageService;
    }

    /**
     * 从请求中获取语言
     *
     * @return 语言代码，如果获取不到则返回默认语言
     */
    public static String getLanguageFromRequest() {
        try {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attributes == null) {
                return DEFAULT_LANGUAGE;
            }

            HttpServletRequest request = attributes.getRequest();
            if (request == null) {
                return DEFAULT_LANGUAGE;
            }

            // 优先从参数中获取
            String language = request.getParameter(LANGUAGE_PARAM);
            if (language != null && !language.trim().isEmpty()) {
                return language.trim();
            }

            // 从请求头中获取
            language = request.getHeader(LANGUAGE_HEADER);
            if (language != null && !language.trim().isEmpty()) {
                language = language.trim();
                // 将 zh-CN 转换为 zh_CN
                language = language.replace("-", "_");
                return language;
            }

            return DEFAULT_LANGUAGE;
        } catch (Exception e) {
            log.warn("获取请求语言失败", e);
            return DEFAULT_LANGUAGE;
        }
    }

    /**
     * 根据编码获取多语言消息
     *
     * @param code 编码
     * @return 消息内容，如果不存在则返回null
     */
    public static String getMessage(String code) {
        if (returnCodeLanguageService == null) {
            log.warn("ReturnCodeLanguageService未初始化，无法获取多语言消息: code={}", code);
            return null;
        }

        String language = getLanguageFromRequest();
        return returnCodeLanguageService.getMessage(code, language);
    }

    /**
     * 根据编码和语言获取消息
     *
     * @param code     编码
     * @param language 语言
     * @return 消息内容，如果不存在则返回null
     */
    public static String getMessage(String code, String language) {
        if (returnCodeLanguageService == null) {
            log.warn("ReturnCodeLanguageService未初始化，无法获取多语言消息: code={}, language={}", code, language);
            return null;
        }

        return returnCodeLanguageService.getMessage(code, language);
    }
}
