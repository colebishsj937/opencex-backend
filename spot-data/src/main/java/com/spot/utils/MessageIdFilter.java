package com.spot.utils;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * <p>
 * 消息ID过滤器 - 防止重复处理MQ消息
 * 使用Redis存储消息ID，自动过期（10分钟）
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Component
@Slf4j
public class MessageIdFilter {

    /**
     * Redis Key前缀
     */
    private static final String REDIS_KEY_PREFIX = "spot:message:id:";

    /**
     * 消息ID过期时间（分钟）
     */
    private static final long EXPIRE_MINUTES = 10;

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 检查消息ID是否已经处理过
     * 
     * @param messageId 消息ID
     * @return true-已处理过，false-未处理过
     */
    public boolean isProcessed(String messageId) {
        if (messageId == null || messageId.trim().isEmpty()) {
            return false;
        }

        try {
            String redisKey = buildRedisKey(messageId);
            Boolean exists = stringRedisTemplate.hasKey(redisKey);
            return Boolean.TRUE.equals(exists);
        } catch (Exception e) {
            log.error("检查消息ID是否已处理时发生错误 - MessageId: {}", messageId, e);
            // Redis异常时返回false，允许消息继续处理，避免因Redis故障导致消息丢失
            return false;
        }
    }

    /**
     * 标记消息ID为已处理
     * 使用Redis存储，设置10分钟过期时间
     * 
     * @param messageId 消息ID
     */
    public void markAsProcessed(String messageId) {
        if (messageId == null || messageId.trim().isEmpty()) {
            return;
        }

        try {
            String redisKey = buildRedisKey(messageId);
            long currentTime = TimeUtils.currentUtcTimestamp();
            
            // 使用SET命令，设置key和过期时间（10分钟）
            // 如果key已存在，则更新过期时间
            stringRedisTemplate.opsForValue().set(redisKey, String.valueOf(currentTime), 
                    EXPIRE_MINUTES, TimeUnit.MINUTES);
            
            log.debug("消息ID已标记为已处理 - MessageId: {}, RedisKey: {}, ExpireMinutes: {}", 
                    messageId, redisKey, EXPIRE_MINUTES);
        } catch (Exception e) {
            log.error("标记消息ID为已处理时发生错误 - MessageId: {}", messageId, e);
            // Redis异常时只记录日志，不抛出异常，避免影响消息处理流程
        }
    }

    /**
     * 构建Redis Key
     * 
     * @param messageId 消息ID
     * @return Redis Key
     */
    private String buildRedisKey(String messageId) {
        return REDIS_KEY_PREFIX + messageId;
    }
}
