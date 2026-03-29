package com.exchange.config;

import org.apache.commons.pool2.impl.GenericObjectPoolConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.redis.connection.*;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettucePoolingClientConfiguration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.util.StringUtils;
import com.exchange.utils.RedisClient;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Redis 配置类
 * 支持 Redis 集群模式和主从模式（哨兵模式、单机模式）
 * 自动识别模式：如果配置了cluster.nodes则使用集群模式，否则使用单机模式
 * 
 * @author Exchange
 */
@AutoConfiguration
@Configuration
public class RedisConfig {

    private static final Logger log = LoggerFactory.getLogger(RedisConfig.class);

    /**
     * Redis 模式：cluster（集群）、sentinel（哨兵主从）、standalone（单机/主从）
     * 默认使用单机模式，如果配置了cluster.nodes则自动切换到集群模式
     */
    @Value("${spring.redis.mode:standalone}")
    private String redisMode;

    /**
     * Redis 集群节点列表
     */
    @Value("${spring.redis.cluster.nodes:}")
    private String clusterNodes;

    /**
     * Redis 集群最大重定向次数
     */
    @Value("${spring.redis.cluster.max-redirects:5}")
    private int maxRedirects;

    /**
     * Redis 哨兵主节点名称
     */
    @Value("${spring.redis.sentinel.master:}")
    private String sentinelMaster;

    /**
     * Redis 哨兵节点列表
     */
    @Value("${spring.redis.sentinel.nodes:}")
    private String sentinelNodes;

    /**
     * Redis 单机/主从模式主机
     */
    @Value("${spring.redis.host:localhost}")
    private String host;

    /**
     * Redis 单机/主从模式端口
     */
    @Value("${spring.redis.port:6379}")
    private int port;

    /**
     * Redis 密码
     */
    @Value("${spring.redis.password:}")
    private String password;

    /**
     * Redis 数据库索引
     */
    @Value("${spring.redis.database:0}")
    private int database;

    /**
     * 连接池最大活跃连接数
     */
    @Value("${spring.redis.lettuce.pool.max-active:300}")
    private int maxActive;

    /**
     * 连接池最大空闲连接数
     */
    @Value("${spring.redis.lettuce.pool.max-idle:8}")
    private int maxIdle;

    /**
     * 连接池最小空闲连接数
     */
    @Value("${spring.redis.lettuce.pool.min-idle:0}")
    private int minIdle;

    /**
     * 连接池最大等待时间（毫秒）
     */
    @Value("${spring.redis.lettuce.pool.max-wait:1000}")
    private long maxWait;

    /**
     * 配置 Redis 连接工厂
     * 支持集群模式、哨兵模式（主从）、单机模式
     */
    @Bean
    public RedisConnectionFactory redisConnectionFactory() {
        // 配置连接池
        GenericObjectPoolConfig<?> poolConfig = new GenericObjectPoolConfig<>();
        poolConfig.setMaxTotal(maxActive);
        poolConfig.setMaxIdle(maxIdle);
        poolConfig.setMinIdle(minIdle);
        poolConfig.setMaxWait(Duration.ofMillis(maxWait));
        poolConfig.setTestOnBorrow(true);
        poolConfig.setTestWhileIdle(true);

        // 配置 Lettuce 连接池
        LettucePoolingClientConfiguration clientConfig = LettucePoolingClientConfiguration.builder()
                .poolConfig(poolConfig)
                .commandTimeout(Duration.ofMillis(3000))
                .build();

        // 根据配置的模式选择相应的连接方式
        // 优先检查是否有集群节点配置，如果有则使用集群模式
        if (StringUtils.hasText(clusterNodes)) {
            // 集群模式：如果配置了cluster.nodes，优先使用集群模式
            log.info("使用Redis集群模式，节点: {}", clusterNodes);
            return createClusterConnectionFactory(clientConfig);
        }
        
        String mode = redisMode.toLowerCase();
        
        if ("sentinel".equals(mode) && StringUtils.hasText(sentinelMaster) && StringUtils.hasText(sentinelNodes)) {
            // 哨兵模式（主从自动切换）
            log.info("使用Redis哨兵模式，主节点: {}, 哨兵节点: {}", sentinelMaster, sentinelNodes);
            return createSentinelConnectionFactory(clientConfig);
        } else {
            // 单机/主从模式（默认）
            log.info("使用Redis单机模式，主机: {}, 端口: {}", host, port);
            return createStandaloneConnectionFactory(clientConfig);
        }
    }

    /**
     * 创建集群模式连接工厂
     */
    private LettuceConnectionFactory createClusterConnectionFactory(LettucePoolingClientConfiguration clientConfig) {
        // 解析节点列表，处理空格
        List<String> nodes = Arrays.stream(clusterNodes.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .collect(Collectors.toList());
        
        RedisClusterConfiguration clusterConfiguration = new RedisClusterConfiguration(nodes);
        clusterConfiguration.setMaxRedirects(maxRedirects);
        
        if (StringUtils.hasText(password)) {
            clusterConfiguration.setPassword(password);
        }

        return new LettuceConnectionFactory(clusterConfiguration, clientConfig);
    }

    /**
     * 创建哨兵模式连接工厂（主从自动切换）
     */
    private LettuceConnectionFactory createSentinelConnectionFactory(LettucePoolingClientConfiguration clientConfig) {
        List<String> sentinels = Arrays.asList(sentinelNodes.split(","));
        RedisSentinelConfiguration sentinelConfiguration = new RedisSentinelConfiguration()
                .master(sentinelMaster);
        
        sentinels.forEach(sentinel -> {
            String[] parts = sentinel.trim().split(":");
            if (parts.length == 2) {
                sentinelConfiguration.sentinel(parts[0], Integer.parseInt(parts[1]));
            }
        });

        if (StringUtils.hasText(password)) {
            sentinelConfiguration.setPassword(password);
        }
        sentinelConfiguration.setDatabase(database);

        return new LettuceConnectionFactory(sentinelConfiguration, clientConfig);
    }

    /**
     * 创建单机/主从模式连接工厂
     */
    private LettuceConnectionFactory createStandaloneConnectionFactory(LettucePoolingClientConfiguration clientConfig) {
        RedisStandaloneConfiguration standaloneConfiguration = new RedisStandaloneConfiguration();
        standaloneConfiguration.setHostName(host);
        standaloneConfiguration.setPort(port);
        standaloneConfiguration.setDatabase(database);
        
        if (StringUtils.hasText(password)) {
            standaloneConfiguration.setPassword(password);
        }

        return new LettuceConnectionFactory(standaloneConfiguration, clientConfig);
    }

    /**
     * 配置 StringRedisTemplate
     */
    @Bean
    public StringRedisTemplate stringRedisTemplate(RedisConnectionFactory redisConnectionFactory) {
        StringRedisTemplate template = new StringRedisTemplate();
        template.setConnectionFactory(redisConnectionFactory);
        return template;
    }

    /**
     * 配置 RedisClient Bean
     */
    @Bean
    @ConditionalOnMissingBean(RedisClient.class)
    public RedisClient redisClient(StringRedisTemplate stringRedisTemplate) {
        return new RedisClient(stringRedisTemplate);
    }

    /**
     * 配置 RedisTemplate，使用 StringRedisSerializer 序列化 key 和 value
     */
    @Bean
    @Primary
    public RedisTemplate<String, Object> redisTemplate(RedisConnectionFactory connectionFactory) {
        RedisTemplate<String, Object> template = new RedisTemplate<>();
        template.setConnectionFactory(connectionFactory);

        // 使用 StringRedisSerializer 来序列化和反序列化 redis 的 key 值
        StringRedisSerializer stringSerializer = new StringRedisSerializer();
        template.setKeySerializer(stringSerializer);
        template.setHashKeySerializer(stringSerializer);

        // 使用 StringRedisSerializer 来序列化和反序列化 redis 的 value 值
        template.setValueSerializer(stringSerializer);
        template.setHashValueSerializer(stringSerializer);

        template.afterPropertiesSet();
        return template;
    }
}

