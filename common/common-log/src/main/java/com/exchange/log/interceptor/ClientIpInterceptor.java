package com.exchange.log.interceptor;

import com.exchange.log.util.ClientIpUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * 客户端 IP 拦截器
 * 在每个 HTTP 请求开始时，自动将客户端 IP 设置到 MDC 中
 * 
 * @author Exchange
 */
public class ClientIpInterceptor implements HandlerInterceptor {
    
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // 在请求开始时，将客户端 IP 设置到 MDC
        ClientIpUtils.setClientIpToMDC(request);
        return true;
    }
    
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, 
                                Object handler, Exception ex) {
        // 在请求结束时，清除 MDC 中的客户端 IP
        ClientIpUtils.clearClientIpFromMDC();
    }
}

