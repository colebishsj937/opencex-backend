package com.exchange.log.util;

import org.slf4j.MDC;

import javax.servlet.http.HttpServletRequest;

/**
 * 客户端 IP 工具类
 * 用于获取真实的客户端 IP 地址，支持代理场景
 * 
 * @author Exchange
 */
public class ClientIpUtils {
    
    /**
     * MDC 中存储客户端 IP 的 key
     */
    public static final String MDC_CLIENT_IP_KEY = "clientIp";
    
    private static final String UNKNOWN = "unknown";
    private static final String LOCALHOST_IPV4 = "127.0.0.1";
    private static final String LOCALHOST_IPV6 = "0:0:0:0:0:0:0:1";
    
    /**
     * 从 HTTP 请求中获取真实的客户端 IP
     * 支持多种代理头：X-Forwarded-For, X-Real-IP, Proxy-Client-IP, WL-Proxy-Client-IP
     * 
     * @param request HTTP 请求对象
     * @return 客户端 IP 地址
     */
    public static String getClientIp(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        
        String ip = null;
        
        // 1. 优先从 X-Forwarded-For 获取（标准代理头）
        ip = request.getHeader("X-Forwarded-For");
        if (isValidIp(ip)) {
            // X-Forwarded-For 可能包含多个 IP，格式：clientIp, proxy1Ip, proxy2Ip
            // 取第一个非 unknown 的有效 IP
            int index = ip.indexOf(",");
            if (index != -1) {
                ip = ip.substring(0, index);
            }
            return ip.trim();
        }
        
        // 2. 从 X-Real-IP 获取（Nginx 代理常用）
        ip = request.getHeader("X-Real-IP");
        if (isValidIp(ip)) {
            return ip;
        }
        
        // 3. 从 Proxy-Client-IP 获取（Apache 代理）
        ip = request.getHeader("Proxy-Client-IP");
        if (isValidIp(ip)) {
            return ip;
        }
        
        // 4. 从 WL-Proxy-Client-IP 获取（WebLogic 代理）
        ip = request.getHeader("WL-Proxy-Client-IP");
        if (isValidIp(ip)) {
            return ip;
        }
        
        // 5. 从 HTTP_CLIENT_IP 获取
        ip = request.getHeader("HTTP_CLIENT_IP");
        if (isValidIp(ip)) {
            return ip;
        }
        
        // 6. 从 HTTP_X_FORWARDED_FOR 获取
        ip = request.getHeader("HTTP_X_FORWARDED_FOR");
        if (isValidIp(ip)) {
            return ip;
        }
        
        // 7. 最后从 Remote Address 获取
        ip = request.getRemoteAddr();
        
        // 处理 IPv6 本地地址
        if (LOCALHOST_IPV6.equals(ip)) {
            ip = LOCALHOST_IPV4;
        }
        
        return ip;
    }
    
    /**
     * 验证 IP 是否有效
     * 
     * @param ip IP 地址
     * @return true 如果 IP 有效且不是 unknown
     */
    private static boolean isValidIp(String ip) {
        return ip != null && !ip.isEmpty() && !UNKNOWN.equalsIgnoreCase(ip);
    }
    
    /**
     * 将客户端 IP 设置到 MDC 中
     * 在拦截器或过滤器中调用此方法
     * 
     * @param request HTTP 请求对象
     */
    public static void setClientIpToMDC(HttpServletRequest request) {
        String clientIp = getClientIp(request);
        if (clientIp != null) {
            MDC.put(MDC_CLIENT_IP_KEY, clientIp);
        }
    }
    
    /**
     * 从 MDC 中获取客户端 IP
     * 
     * @return 客户端 IP，如果不存在则返回 null
     */
    public static String getClientIpFromMDC() {
        return MDC.get(MDC_CLIENT_IP_KEY);
    }
    
    /**
     * 清除 MDC 中的客户端 IP
     */
    public static void clearClientIpFromMDC() {
        MDC.remove(MDC_CLIENT_IP_KEY);
    }
}

