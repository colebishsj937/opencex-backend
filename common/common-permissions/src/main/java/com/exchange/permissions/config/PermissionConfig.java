package com.exchange.permissions.config;

import com.exchange.permissions.interceptor.TokenInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * 权限配置类
 * 注册Token拦截器
 *
 * @author Exchange
 */
@AutoConfiguration
@Configuration
public class PermissionConfig implements WebMvcConfigurer {

    /**
     * 完全排除的路径（不经过拦截器），可通过配置文件配置
     * 格式：逗号分隔的路径列表
     * 默认排除：错误页面、健康检查、Swagger等
     */
    @Value("${exchange.permissions.exclude-paths:}")
    private String excludePaths;

    /**
     * Token验证排除的路径，可通过配置文件配置
     * 格式：逗号分隔的路径列表
     * 这些路径不需要验证token，但仍需要验证sign（仅针对v10+）
     * 使用场景：公开接口（如登录、注册等）
     */
    @Value("${exchange.permissions.token-exclude-paths:}")
    private String tokenExcludePaths;

    /**
     * Sign验证排除的路径，可通过配置文件配置
     * 格式：逗号分隔的路径列表
     * 这些路径不需要验证sign，但仍需要验证token
     * 注意：低于最小签名版本的接口会自动跳过sign验证
     */
    @Value("${exchange.permissions.sign-exclude-paths:}")
    private String signExcludePaths;

    /**
     * 请求时间验证排除的路径，可通过配置文件配置（支持从Nacos配置中心读取）
     * 格式：逗号分隔的路径列表，支持 Ant 路径匹配模式
     * 这些路径即使开启了请求时间验证，也不需要校验请求时间参数
     * 配置项：exchange.permissions.request-time-validation.exclude-paths
     */
    @Value("${exchange.permissions.request-time-validation.exclude-paths:}")
    private String requestTimeExcludePaths;

    /**
     * 最小签名版本号，可通过配置文件配置
     * 格式：数字，例如 10 表示 v10 及以上版本需要签名验证
     * 默认值：10
     * 配置项：exchange.permissions.min-sign-version
     */
    @Value("${exchange.permissions.min-sign-version:10}")
    private Integer minSignVersion;

    /**
     * 请求防抖排除的路径，可通过配置文件配置
     * 格式：逗号分隔的路径列表，支持 Ant 路径匹配模式
     * 这些路径不需要进行防抖检查
     * 配置项：exchange.permissions.debounce.exclude-paths
     */
    @Value("${exchange.permissions.debounce.exclude-paths:}")
    private String debounceExcludePaths;

    /**
     * 创建 TokenInterceptor Bean
     */
    @Bean
    public TokenInterceptor tokenInterceptor() {
        TokenInterceptor interceptor = new TokenInterceptor();
        // 设置最小签名版本号
        interceptor.setMinSignVersion(minSignVersion);
        return interceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 创建拦截器实例
        TokenInterceptor interceptor = tokenInterceptor();
        
        // 解析完全排除的路径
        List<String> excludePathList = new ArrayList<>();
        if (StringUtils.hasText(excludePaths)) {
            excludePathList = Arrays.asList(excludePaths.split(","));
        }

        // 解析token排除路径
        List<String> tokenExcludePathList = new ArrayList<>();
        if (StringUtils.hasText(tokenExcludePaths)) {
            tokenExcludePathList = Arrays.asList(tokenExcludePaths.split(","));
        }

        // 解析sign排除路径
        List<String> signExcludePathList = new ArrayList<>();
        if (StringUtils.hasText(signExcludePaths)) {
            signExcludePathList = Arrays.asList(signExcludePaths.split(","));
        }

        // 解析请求时间验证排除路径
        List<String> requestTimeExcludePathList = new ArrayList<>();
        if (StringUtils.hasText(requestTimeExcludePaths)) {
            requestTimeExcludePathList = Arrays.asList(requestTimeExcludePaths.split(","));
        }

        // 解析请求防抖排除路径
        List<String> debounceExcludePathList = new ArrayList<>();
        if (StringUtils.hasText(debounceExcludePaths)) {
            debounceExcludePathList = Arrays.asList(debounceExcludePaths.split(","));
        }

        // 设置拦截器的排除路径配置
        interceptor.setExcludePaths(excludePathList);
        interceptor.setTokenExcludePaths(tokenExcludePathList);
        interceptor.setSignExcludePaths(signExcludePathList);
        interceptor.setRequestTimeExcludePaths(requestTimeExcludePathList);
        interceptor.setDebounceExcludePaths(debounceExcludePathList);

        // 注册拦截器
        registry.addInterceptor(interceptor)
            .addPathPatterns("/**")  // 拦截所有请求
            .excludePathPatterns(excludePathList.toArray(new String[0]));
    }
}

