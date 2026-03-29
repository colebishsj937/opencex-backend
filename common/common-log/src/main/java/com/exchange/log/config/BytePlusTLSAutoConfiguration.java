package com.exchange.log.config;

import com.exchange.log.interceptor.ClientIpInterceptor;
import com.exchange.log.util.TLSClientUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.annotation.PostConstruct;

/**
 * BytePlus TLS 自动配置类
 * 自动注册 BytePlusTLSProperties 和 ClientIpInterceptor
 * 自动初始化 Log4j2 系统属性
 * 根据应用名称自动创建Topic
 * 
 * @author Exchange
 */
@Configuration
@EnableConfigurationProperties(BytePlusTLSProperties.class)
public class BytePlusTLSAutoConfiguration {

    private static final Logger logger = LoggerFactory.getLogger(BytePlusTLSAutoConfiguration.class);

    private final BytePlusTLSProperties bytePlusTLSProperties;
    
    @Value("${spring.application.name:}")
    private String applicationName;

    public BytePlusTLSAutoConfiguration(BytePlusTLSProperties bytePlusTLSProperties) {
        this.bytePlusTLSProperties = bytePlusTLSProperties;
    }

    /**
     * 在 Spring Boot 启动后设置系统属性，供 Log4j2 Appender 使用
     * 因为 Log4j2 在 Spring Boot 启动之前初始化，此时 Spring 属性还没有加载
     * <p>
     * 配置读取方式：
     * 1. 仅从环境变量读取 TLS 配置（不再从配置文件读取）
     * 2. 根据应用名称自动创建Topic
     * <p>
     * 推荐通过环境变量动态获取火山引擎密钥等身份认证信息，以免AccessKey硬编码引发数据安全风险
     */
    @PostConstruct
    public void initBytePlusTLS() {
        // 检查是否启用（从环境变量读取）
        String enabledStr = System.getenv("BYTEPLUS_TLS_ENABLED");
        boolean enabled = "true".equalsIgnoreCase(enabledStr) 
            || (bytePlusTLSProperties != null && bytePlusTLSProperties.isEnabled());
        
        if (!enabled) {
            logger.debug("BytePlus TLS 未启用，跳过初始化");
            return;
        }

        // 仅从环境变量读取配置
        String endpoint = System.getenv("BYTEPLUS_TLS_ENDPOINT");
        if (isEmpty(endpoint)) {
            endpoint = System.getenv("VOLCENGINE_ENDPOINT");
        }
        
        String accessKeyId = System.getenv("BYTEPLUS_TLS_ACCESS_KEY_ID");
        if (isEmpty(accessKeyId)) {
            accessKeyId = System.getenv("VOLCENGINE_ACCESS_KEY_ID");
        }
        
        String accessKeySecret = System.getenv("BYTEPLUS_TLS_ACCESS_KEY_SECRET");
        if (isEmpty(accessKeySecret)) {
            accessKeySecret = System.getenv("VOLCENGINE_ACCESS_KEY_SECRET");
        }
        
        String region = System.getenv("BYTEPLUS_TLS_REGION");
        if (isEmpty(region)) {
            region = System.getenv("VOLCENGINE_REGION");
            if (isEmpty(region)) {
                region = "ap-southeast-1"; // 默认值
            }
        }
        
        String projectName = System.getenv("BYTEPLUS_TLS_PROJECT_NAME");
        if (isEmpty(projectName)) {
            projectName = System.getenv("VOLCENGINE_PROJECT_NAME");
        }
        
        // 验证必需配置
        if (isEmpty(endpoint) || isEmpty(accessKeyId) || isEmpty(accessKeySecret) 
            || isEmpty(projectName)) {
            logger.warn("BytePlus TLS 配置不完整，跳过初始化。请检查以下环境变量：");
            logger.warn("  - BYTEPLUS_TLS_ENDPOINT 或 VOLCENGINE_ENDPOINT: {}", isEmpty(endpoint) ? "✗ (缺失或为空)" : "✓");
            logger.warn("  - BYTEPLUS_TLS_ACCESS_KEY_ID 或 VOLCENGINE_ACCESS_KEY_ID: {}", isEmpty(accessKeyId) ? "✗ (缺失或为空)" : "✓");
            logger.warn("  - BYTEPLUS_TLS_ACCESS_KEY_SECRET 或 VOLCENGINE_ACCESS_KEY_SECRET: {}", isEmpty(accessKeySecret) ? "✗ (缺失或为空)" : "✓");
            logger.warn("  - BYTEPLUS_TLS_PROJECT_NAME 或 VOLCENGINE_PROJECT_NAME: {}", isEmpty(projectName) ? "✗ (缺失或为空)" : "✓");
            return;
        }
        
        // 根据项目名称获取或创建项目，获取项目ID
        String projectId = TLSClientUtil.getOrCreateProject(endpoint, region, accessKeyId, 
                accessKeySecret, projectName);
        if (isEmpty(projectId)) {
            logger.error("无法获取或创建Project: {}，跳过初始化", projectName);
            return;
        }

        // 获取应用名称作为Topic名称
        String topicName = applicationName;
        if (isEmpty(topicName)) {
            topicName = System.getenv("APP_NAME");
            if (isEmpty(topicName)) {
                topicName = System.getProperty("spring.application.name");
                if (isEmpty(topicName)) {
                    logger.warn("无法获取应用名称，无法自动创建Topic。请设置 spring.application.name 或 APP_NAME 环境变量");
                    return;
                }
            }
        }
        
        // 根据应用名称创建Topic
        String topicId = System.getenv("BYTEPLUS_TLS_TOPIC_ID");
        if (isEmpty(topicId)) {
            topicId = System.getenv("VOLCENGINE_TOPIC_ID");
        }
        
        // 如果未指定Topic ID，则尝试创建Topic
        if (isEmpty(topicId)) {
            topicId = TLSClientUtil.createTopicIfNotExists(endpoint, region, accessKeyId, 
                    accessKeySecret, projectName, topicName);
            
            if (isEmpty(topicId)) {
                logger.warn("创建Topic失败或Topic已存在但无法获取Topic ID，请手动设置 BYTEPLUS_TLS_TOPIC_ID 环境变量");
                return;
            }
        }

        // 读取批量大小和刷新间隔（从环境变量或使用默认值）
        String batchSizeStr = System.getenv("BYTEPLUS_TLS_BATCH_SIZE");
        int batchSize = 100;
        if (!isEmpty(batchSizeStr)) {
            try {
                batchSize = Integer.parseInt(batchSizeStr);
            } catch (NumberFormatException e) {
                logger.warn("BYTEPLUS_TLS_BATCH_SIZE 格式错误，使用默认值: 100");
            }
        }
        
        String flushIntervalStr = System.getenv("BYTEPLUS_TLS_FLUSH_INTERVAL_SECONDS");
        int flushIntervalSeconds = 5;
        if (!isEmpty(flushIntervalStr)) {
            try {
                flushIntervalSeconds = Integer.parseInt(flushIntervalStr);
            } catch (NumberFormatException e) {
                logger.warn("BYTEPLUS_TLS_FLUSH_INTERVAL_SECONDS 格式错误，使用默认值: 5");
            }
        }

        // 将配置设置为系统属性，供 Log4j2 使用
        System.setProperty("byteplus.tls.enabled", "true");
        System.setProperty("byteplus.tls.endpoint", endpoint);
        System.setProperty("byteplus.tls.accessKeyId", accessKeyId);
        System.setProperty("byteplus.tls.accessKeySecret", accessKeySecret);
        System.setProperty("byteplus.tls.region", region);
        System.setProperty("byteplus.tls.projectId", projectId);
        System.setProperty("byteplus.tls.topicId", topicId);
        System.setProperty("byteplus.tls.batchSize", String.valueOf(batchSize));
        System.setProperty("byteplus.tls.flushIntervalSeconds", String.valueOf(flushIntervalSeconds));

        // 验证 Appender 是否已加载（不重新加载配置，避免重复创建 Appender）
        boolean appenderEnabled = false;
        try {
            Object context = org.apache.logging.log4j.LogManager.getContext(false);
            
            // 检查是否为 Log4j2 的 LoggerContext（避免 ClassCastException）
            if (context instanceof org.apache.logging.log4j.core.LoggerContext) {
                org.apache.logging.log4j.core.LoggerContext loggerContext = 
                        (org.apache.logging.log4j.core.LoggerContext) context;
                org.apache.logging.log4j.core.config.Configuration config = loggerContext.getConfiguration();
                org.apache.logging.log4j.core.Appender appender = config.getAppender("BytePlusTLS");

                if (appender instanceof com.exchange.log.appender.BytePlusTLSAppender) {
                    appenderEnabled = true;
                } else if (appender != null) {
                    logger.warn("⚠ BytePlusTLS Appender 存在但类型不正确: {}", appender.getClass().getName());
                } else {
                    logger.warn("⚠ BytePlusTLS Appender 未找到，请检查 log4j2.xml 配置");
                }
            } else {
                logger.warn("⚠ 当前日志系统不是 Log4j2 ({}), BytePlus TLS 日志上报可能无法工作。" +
                        "请确保已排除 spring-boot-starter-logging 依赖。", context.getClass().getName());
            }
        } catch (Exception e) {
            logger.debug("检查 BytePlus TLS Appender 状态时出错: {}", e.getMessage());
        }
        
        if (appenderEnabled) {
            logger.info("✓ BytePlus TLS 已启用 (project: {}, topic: {})", projectName, topicName);
        }
    }
    
    /**
     * 检查字符串是否为空
     */
    private static boolean isEmpty(String str) {
        return str == null || str.trim().isEmpty();
    }
    
    /**
     * 注册客户端 IP 拦截器配置（仅在 Web 应用中生效）
     */
    @Configuration
    @ConditionalOnWebApplication
    public static class ClientIpInterceptorConfiguration implements WebMvcConfigurer {
        
        @Bean
        public ClientIpInterceptor clientIpInterceptor() {
            return new ClientIpInterceptor();
        }
        
        @Override
        public void addInterceptors(InterceptorRegistry registry) {
            registry.addInterceptor(clientIpInterceptor())
                    .addPathPatterns("/**"); // 拦截所有请求
        }
    }
}

