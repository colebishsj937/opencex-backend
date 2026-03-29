package com.exchange.config;

import com.alibaba.cloud.nacos.NacosConfigProperties;
import com.alibaba.cloud.nacos.NacosDiscoveryProperties;
import com.alibaba.nacos.api.NacosFactory;
import com.alibaba.nacos.api.config.ConfigService;
import com.alibaba.nacos.api.exception.NacosException;
import com.alibaba.nacos.api.naming.NamingService;
import com.alibaba.nacos.common.utils.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.Properties;

/** Nacos发现配置 */
@EnableDiscoveryClient
@Configuration
public class NacosDiscoveryConfiguration {

    /**
     * Nacos 服务器地址（多个地址用逗号分隔，如：127.0.0.1:8848,127.0.0.1:8849）
     */
    @Value("${spring.cloud.nacos.server-addr:127.0.0.1:8848}")
    private String serverAddr;

    /**
     * 命名空间（用于环境隔离，如 dev/test/prod，默认空）
     */
    @Value("${spring.cloud.nacos.namespace:}")
    private String namespace;

    /**
     * 配置中心分组（默认 DEFAULT_GROUP）
     */
    @Value("${spring.cloud.nacos.config.group:DEFAULT_GROUP}")
    private String configGroup;

    /**
     * 配置中心数据ID前缀（默认取 spring.application.name）
     */
    @Value("${spring.cloud.nacos.config.prefix:${spring.application.name:}}")
    private String configPrefix;

    /**
     * 配置中心文件格式（默认 properties）
     */
    @Value("${spring.cloud.nacos.config.file-extension:properties}")
    private String configFileExtension;

    /**
     * 服务发现分组（默认 DEFAULT_GROUP）
     */
    @Value("${spring.cloud.nacos.discovery.group:DEFAULT_GROUP}")
    private String discoveryGroup;

    /**
     * 服务发现注册的服务名（默认取 spring.application.name）
     */
    @Value("${spring.cloud.nacos.discovery.service:${spring.application.name:}}")
    private String serviceName;

    /**
     * 服务发现注册的端口（默认取 server.port）
     */
    @Value("${spring.cloud.nacos.discovery.port:${server.port:8080}}")
    private int servicePort;

    /**
     * Nacos 登录用户名（若开启认证）
     */
    @Value("${spring.cloud.nacos.username:}")
    private String username;

    /**
     * Nacos 登录密码（若开启认证）
     */
    @Value("${spring.cloud.nacos.password:}")
    private String password;


    /**
     * 创建 Nacos 配置中心客户端（ConfigService）
     * 用于获取/监听配置
     */
    @Bean
    @ConditionalOnMissingBean
    public ConfigService nacosConfigService() throws NacosException {
        Properties properties = new Properties();
        properties.put("serverAddr", serverAddr);
        // 命名空间（环境隔离）
        if (StringUtils.hasText(namespace)) {
            properties.put("namespace", namespace);
        }
        // 认证信息（若Nacos服务端开启了用户名密码认证）
        if (StringUtils.hasText(username)) {
            properties.put("username", username);
        }
        if (StringUtils.hasText(password)) {
            properties.put("password", password);
        }
        // 其他配置中心参数（如超时时间等，可按需添加）
        properties.put("configTimeout", "5000"); // 配置请求超时时间（毫秒）
        return NacosFactory.createConfigService(properties);
    }

    /**
     * 创建 Nacos 服务发现客户端（NamingService）
     * 用于服务注册/发现
     */
    @Bean
    @ConditionalOnMissingBean
    public NamingService nacosNamingService() throws NacosException {
        Properties properties = new Properties();
        properties.put("serverAddr", serverAddr);
        // 命名空间（环境隔离）
        if (StringUtils.hasText(namespace)) {
            properties.put("namespace", namespace);
        }
        // 认证信息
        if (StringUtils.hasText(username)) {
            properties.put("username", username);
        }
        if (StringUtils.hasText(password)) {
            properties.put("password", password);
        }
        // 其他服务发现参数
        properties.put("namingTimeout", "5000"); // 服务发现超时时间（毫秒）
        return NacosFactory.createNamingService(properties);
    }

    /**
     * 配置 Nacos 配置中心属性（供 Spring Cloud 集成使用）
     * 与 Spring Cloud Alibaba Nacos 自动配置兼容
     */
    @Bean
    public NacosConfigProperties nacosConfigProperties() {
        NacosConfigProperties properties = new NacosConfigProperties();
        properties.setServerAddr(serverAddr);
        properties.setNamespace(namespace);
        properties.setGroup(configGroup);
        properties.setPrefix(configPrefix);
        properties.setFileExtension(configFileExtension);
        properties.setUsername(username);
        properties.setPassword(password);
        return properties;
    }

    /**
     * 配置 Nacos 服务发现属性（供 Spring Cloud 集成使用）
     * 与 Spring Cloud Alibaba Nacos 自动配置兼容
     */
    @Bean
    public NacosDiscoveryProperties nacosDiscoveryProperties() {
        NacosDiscoveryProperties properties = new NacosDiscoveryProperties();
        properties.setServerAddr(serverAddr);
        properties.setNamespace(namespace);
        properties.setGroup(discoveryGroup);
        properties.setService(serviceName);
        properties.setPort(servicePort);
        properties.setUsername(username);
        properties.setPassword(password);
        return properties;
    }
}