package com.user.config;

import com.user.util.MD5Util;
import feign.RequestInterceptor;
import feign.RequestTemplate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;

/**
 * Feign 客户端配置
 * 用于为 Feign 请求添加认证信息
 */
@Slf4j
@Configuration
public class FeignConfig {

    /**
     * 创建 Feign 请求拦截器
     * 为所有 Feign 请求添加必要的请求头，包括签名
     */
    @Bean
    public RequestInterceptor requestInterceptor() {
        return new RequestInterceptor() {
            @Override
            public void apply(RequestTemplate template) {
                // 获取当前请求的上下文
                ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
                
                // 设置必要的请求头
                String exchangeClient = "web";
                String exchangeToken = "";
                String exchangeLanguage = "zh_CN";
                String exchangePath = template.url();
                String requestTime = String.valueOf(System.currentTimeMillis());
                
                if (attributes != null) {
                    HttpServletRequest request = attributes.getRequest();
                    
                    // 传递必要的请求头到 Feign 请求
                    // 1. 传递 token（如果有）
                    String token = request.getHeader("exchange-token");
                    if (StringUtils.hasText(token)) {
                        exchangeToken = token;
                    }
                    
                    // 2. 传递 client 信息
                    String client = request.getHeader("exchange-client");
                    if (StringUtils.hasText(client)) {
                        exchangeClient = client;
                    }
                    
                    // 3. 传递 language 信息
                    String language = request.getHeader("exchange-language");
                    if (StringUtils.hasText(language)) {
                        exchangeLanguage = language;
                    }
                    
                    // 4. 传递 path 信息（用于签名验证）
                    String path = request.getHeader("exchange-path");
                    if (StringUtils.hasText(path)) {
                        exchangePath = path;
                    }
                    
                    // 5. 传递 requestTime（用于签名验证）
                    String reqTime = request.getHeader("request-time");
                    if (StringUtils.hasText(reqTime)) {
                        requestTime = reqTime;
                    }
                }
                
                // 设置请求头
                template.header("exchange-client", exchangeClient);
                template.header("exchange-language", exchangeLanguage);
                template.header("exchange-path", exchangePath);
                template.header("request-time", requestTime);
                
                // 如果 token 不为空，也设置
                if (StringUtils.hasText(exchangeToken)) {
                    template.header("exchange-token", exchangeToken);
                }
                
                // 计算并设置签名
                // 签名计算方式：MD5(exchange-client + "," + exchange-token + "," + exchange-language + "," + exchange-path + "," + request-time)
                String signString = exchangeClient + "," + exchangeToken + "," + exchangeLanguage + "," + exchangePath + "," + requestTime;
                String sign = MD5Util.getMD5(signString);
                template.header("sign", sign);
                
                log.debug("Feign request to {} with headers: client={}, language={}, path={}, time={}, sign={}", 
                        template.url(), exchangeClient, exchangeLanguage, exchangePath, requestTime, sign);
            }
        };
    }
}

