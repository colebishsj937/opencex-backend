package com.user.interceptor;

import com.user.enums.WebApiResultType;
import com.user.service.IReturnCodeLanguageService;
import com.user.util.Result;
import com.user.utils.MultiLanguageUtil;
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
 * 多语言响应拦截器（与 spot、futures 项目保持一致）
 * 在返回响应前，根据code从多语言缓存中获取对应的消息，并替换占位符
 */
@Slf4j
@ControllerAdvice
public class MultiLanguageResponseInterceptor implements ResponseBodyAdvice<Result<?>> {

    @Autowired
    private IReturnCodeLanguageService returnCodeLanguageService;

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        // 只处理返回类型为 Result 的方法
        return Result.class.isAssignableFrom(returnType.getParameterType());
    }

    @Override
    public Result<?> beforeBodyWrite(Result<?> body, MethodParameter returnType,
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
                // 直接使用多语言消息
                body.setMsg(multiLangMessageTemplate);
            } else {
                // 如果缓存和数据库都不存在，使用默认的系统错误码
                WebApiResultType defaultErrorCode = WebApiResultType.ParameterError;
                String defaultMessage = defaultErrorCode.getMessage();
                
                // 如果原始消息不为空，保持原始消息；否则使用默认消息
                if (body.getMsg() == null || body.getMsg().trim().isEmpty()) {
                    body.setMsg(defaultMessage);
                }
            }
        } catch (Exception e) {
            log.warn("获取多语言消息失败: code={}", code, e);
            // 如果获取失败，使用默认的系统错误码
            WebApiResultType defaultErrorCode = WebApiResultType.ParameterError;
            body.setCode(defaultErrorCode.getCode());
            body.setMsg(defaultErrorCode.getMessage());
        }

        return body;
    }
}
