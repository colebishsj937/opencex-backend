package com.spot.interceptor;

import com.spot.enums.ApiResultCode;
import com.spot.resp.ApiResultVo;
import com.spot.service.IReturnCodeLanguageService;
import com.spot.utils.MultiLanguageUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.util.List;

/**
 * 多语言响应拦截器（与 futures 项目保持一致）
 * 在返回响应前，根据code从多语言缓存中获取对应的消息，并替换占位符
 */
@Slf4j
@ControllerAdvice
public class MultiLanguageResponseInterceptor implements ResponseBodyAdvice<ApiResultVo<?>> {

    @Autowired
    private IReturnCodeLanguageService returnCodeLanguageService;

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        // 只处理返回类型为 ApiResultVo 的方法
        return ApiResultVo.class.isAssignableFrom(returnType.getParameterType());
    }

    @Override
    public ApiResultVo<?> beforeBodyWrite(ApiResultVo<?> body, MethodParameter returnType,
                                          MediaType selectedContentType,
                                          Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                          ServerHttpRequest request, ServerHttpResponse response) {
        if (body == null) {
            return body;
        }

        String code = body.getCode();
        if (code == null || code.trim().isEmpty()) {
            return body;
        }

        try {
            // 从多语言缓存中获取消息模板
            String multiLangMessageTemplate = MultiLanguageUtil.getMessage(code);
            
            // 如果缓存中不存在，从数据库查询并更新缓存
            if (multiLangMessageTemplate == null || multiLangMessageTemplate.trim().isEmpty()) {
                String language = MultiLanguageUtil.getLanguageFromRequest();
                multiLangMessageTemplate = returnCodeLanguageService.getMessageFromDatabaseAndCache(code, language);
            }
            
            if (multiLangMessageTemplate != null && !multiLangMessageTemplate.trim().isEmpty()) {
                // 如果存在格式化参数，替换占位符
                List<Object> messageArgs = body.getMessageArgs();
                if (messageArgs != null && !messageArgs.isEmpty()) {
                    String formattedMessage = formatMessage(multiLangMessageTemplate, messageArgs);
                    body.setMessage(formattedMessage);
                } else {
                    // 没有格式化参数，直接使用多语言消息
                    body.setMessage(multiLangMessageTemplate);
                }
            } else {
                // 如果缓存和数据库都不存在，使用默认的系统错误码
                ApiResultCode defaultErrorCode = ApiResultCode.QUERY_FAILED;
                String defaultMessage = defaultErrorCode.getMessage();
                
                // 如果存在格式化参数，尝试格式化默认消息
                List<Object> messageArgs = body.getMessageArgs();
                if (messageArgs != null && !messageArgs.isEmpty()) {
                    String formattedMessage = formatMessage(defaultMessage, messageArgs);
                    body.setMessage(formattedMessage);
                } else {
                    // 如果原始消息不为空，保持原始消息；否则使用默认消息
                    if (body.getMessage() == null || body.getMessage().trim().isEmpty()) {
                        body.setMessage(defaultMessage);
                    }
                }
            }
        } catch (Exception e) {
            log.warn("获取多语言消息失败: code={}", code, e);
            // 如果获取失败，使用原始消息，不影响响应
        }

        return body;
    }

    /**
     * 格式化消息，替换占位符 {0}, {1}, {2} 等
     *
     * @param template 消息模板
     * @param args     格式化参数
     * @return 格式化后的消息
     */
    private String formatMessage(String template, List<Object> args) {
        if (template == null || template.trim().isEmpty()) {
            return template;
        }

        if (args == null || args.isEmpty()) {
            return template;
        }

        String result = template;
        for (int i = 0; i < args.size(); i++) {
            String placeholder = "{" + i + "}";
            String value = args.get(i) != null ? String.valueOf(args.get(i)) : "";
            result = result.replace(placeholder, value);
        }

        return result;
    }
}
