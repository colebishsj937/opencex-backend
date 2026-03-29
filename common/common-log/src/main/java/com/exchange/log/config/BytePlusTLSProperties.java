package com.exchange.log.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * BytePlus TLS 配置属性
 * 
 * @author Exchange
 */
@Data
@ConfigurationProperties(prefix = "byteplus.tls")
public class BytePlusTLSProperties {
    
    /**
     * 是否启用 BytePlus TLS
     */
    private boolean enabled = false;
    
    /**
     * TLS 服务端点
     */
    private String endpoint;
    
    /**
     * 访问密钥 ID
     */
    private String accessKeyId;
    
    /**
     * 访问密钥 Secret
     */
    private String accessKeySecret;
    
    /**
     * 区域（Region）
     */
    private String region = "ap-southeast-1";
    
    /**
     * 项目 ID
     */
    private String projectId;
    
    /**
     * 主题 ID（Topic ID）
     */
    private String topicId;
    
    /**
     * 批量发送大小
     */
    private int batchSize = 100;
    
    /**
     * 刷新间隔（秒）
     */
    private int flushIntervalSeconds = 5;
}

