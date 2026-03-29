package com.spot.utils;

import com.alibaba.fastjson2.JSON;
import com.spot.entity.dto.UserHeader;
import lombok.extern.slf4j.Slf4j;
import org.springframework.util.StringUtils;

import javax.servlet.http.HttpServletRequest;

/**
 * 请求工具类
 */
@Slf4j
public class RequestUtils {

    /**
     * 从请求头中获取用户信息对象
     * 请求头名称: user (JSON格式)
     *
     * @param request HTTP请求
     * @return 用户信息对象，如果获取失败返回null
     */
    public static UserHeader getUserFromHeader(HttpServletRequest request) {
        if (request == null) {
            return null;
        }

        String userJson = request.getHeader("user");
        if (!StringUtils.hasText(userJson)) {
            return null;
        }

        try {
            // 解析JSON字符串为UserHeader对象
            UserHeader userHeader = JSON.parseObject(userJson.trim(), UserHeader.class);
            return userHeader;
        } catch (Exception e) {
            log.error("Failed to parse user header JSON, value: {}", userJson, e);
            return null;
        }
    }

    /**
     * 从请求头中获取用户ID
     * 请求头名称: user (JSON格式)
     *
     * @param request HTTP请求
     * @return 用户ID，如果获取失败返回null
     */
    public static Long getUserIdFromHeader(HttpServletRequest request) {
        UserHeader userHeader = getUserFromHeader(request);
        if (userHeader != null) {
            return userHeader.getId();
        }
        return null;
    }

    /**
     * 从请求头中获取用户信息对象，如果获取失败则抛出异常
     *
     * @param request HTTP请求
     * @return 用户信息对象
     * @throws IllegalArgumentException 如果用户信息为空或格式错误
     */
    public static UserHeader getUserFromHeaderOrThrow(HttpServletRequest request) {
        UserHeader userHeader = getUserFromHeader(request);
        if (userHeader == null || userHeader.getId() == null) {
            throw new IllegalArgumentException("用户信息不能为空，请检查请求头中的user字段");
        }
        return userHeader;
    }

    /**
     * 从请求头中获取用户ID，如果获取失败则抛出异常
     *
     * @param request HTTP请求
     * @return 用户ID
     * @throws IllegalArgumentException 如果用户ID为空或格式错误
     */
    public static Long getUserIdFromHeaderOrThrow(HttpServletRequest request) {
        UserHeader userHeader = getUserFromHeaderOrThrow(request);
        return userHeader.getId();
    }
}
