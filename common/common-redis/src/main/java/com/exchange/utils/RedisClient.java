package com.exchange.utils;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.ReturnType;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import com.alibaba.fastjson2.JSON;

import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Component
public class RedisClient {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    private static RedisClient redisClient;

    {
        redisClient = this;
    }

    /**
     * The default expiration time, in seconds
     * 默认过期时长，单位：秒
     */
    public static final long DEFAULT_EXPIRE = 60 * 60 * 24;

    @Autowired
    public RedisClient(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 获取Redis值
     */
    public static String getString(String key) {
        return redisClient.stringRedisTemplate.opsForValue().get(key);
    }

    /**
     * 设置指定key value
     */
    public static void set(String key, String value) {
        redisClient.stringRedisTemplate.opsForValue().set(key, value);
    }

    /**
     * 设置key并设置过期时间
     */
    public static void setAndExpire(String key, String value, Long expireTime, TimeUnit unit) {
        redisClient.stringRedisTemplate.opsForValue().set(key, value, expireTime, unit);
    }

    /**
     * 判断key是否存在
     */
    public static Boolean existsKey(String key) {
        return redisClient.stringRedisTemplate.hasKey(key);
    }

    /**
     * 获取key过期时间
     */
    public static Long ttlKey(String key, TimeUnit unit) {
        return redisClient.stringRedisTemplate.getExpire(key, unit);
    }

    /**
     * 重命名key
     */
    public static void renameKey(String oldKey, String newKey) {
        redisClient.stringRedisTemplate.rename(oldKey, newKey);
    }

    /**
     * newKey不存在时才重命名
     */
    public static Boolean renameKeyNotExist(String oldKey, String newKey) {
        return redisClient.stringRedisTemplate.renameIfAbsent(oldKey, newKey);
    }

    /**
     * 删除key
     */
    public static Boolean deleteKey(String key) {
        return redisClient.stringRedisTemplate.delete(key);
    }

    /**
     * 删除多个key
     */
    public static void deleteKey(String... keys) {
        Set<String> kSet = Stream.of(keys).collect(Collectors.toSet());
        redisClient.stringRedisTemplate.delete(kSet);
    }

    /**
     * 删除Key集合
     */
    public static void deleteKey(Collection<String> keys) {
        Set<String> kSet = new HashSet<>(keys);
        redisClient.stringRedisTemplate.delete(kSet);
    }

    /**
     * 设置key的生命周期
     */
    public static void expireKey(String key, long time, TimeUnit timeUnit) {
        redisClient.stringRedisTemplate.expire(key, time, timeUnit);
    }

    /**
     * 指定key在指定日期过期
     */
    public static void expireKeyAt(String key, Date date) {
        redisClient.stringRedisTemplate.expireAt(key, date);
    }

    /**
     * 查询key的生命周期
     */
    public static Long getKeyExpire(String key, TimeUnit timeUnit) {
        return redisClient.stringRedisTemplate.getExpire(key, timeUnit);
    }

    /**
     * 将key设置为永久有效
     */
    public static void persistKey(String key) {
        redisClient.stringRedisTemplate.persist(key);
    }

    /**
     * redis计数器
     */
    public static Long incrKey(String key) {
        return redisClient.stringRedisTemplate.opsForValue().increment(key);
    }

    /**
     * redis加减计数器
     */
    public static Long incrKeyBy(String key, Long val) {
        return redisClient.stringRedisTemplate.opsForValue().increment(key, val);
    }

    /**
     * Double类型redis加减计数器
     */
    public static Double incrKeyBy(String key, Double val) {
        return redisClient.stringRedisTemplate.opsForValue().increment(key, val);
    }

    /**
     * 设置hash字段key value
     */
    public static void hset(String key, Object hk, Object hv) {
        redisClient.stringRedisTemplate.opsForHash().put(key, hk, hv);
    }

    /**
     * 校验hash中hk是否存在
     */
    public static boolean hexists(String key, String hk) {
        return redisClient.stringRedisTemplate.opsForHash().hasKey(key, hk);
    }

    /**
     * 获取hash字段value
     */
    public static String hgetString(String key, String hk) {
        return (String) redisClient.stringRedisTemplate.opsForHash().get(key, hk);
    }

    public static <T> T hgetJson(String key, Object hk, Class<T> clazz) {
        Object o = redisClient.stringRedisTemplate.opsForHash().get(key, hk);
        return o == null ? null : JSON.parseObject(String.valueOf(o), clazz);
    }

    /**
     * Get redis value
     *
     * @param key key
     * @return value
     */
    public static Object getObject(String key) {
        return redisClient.stringRedisTemplate.opsForValue().get(key);
    }




    /**
     * 获取hash字段value
     */
    public static Object hget(String key, String hk) {
        return redisClient.stringRedisTemplate.opsForHash().get(key, hk);
    }

    /**
     * 删除hash字段
     */
    public static void hdel(String key, Object... hk) {
        redisClient.stringRedisTemplate.opsForHash().delete(key, hk);
    }

    /**
     * hash字段增量
     */
    public static Long hinrc(String key, String hk, Long l) {
        return redisClient.stringRedisTemplate.opsForHash().increment(key, hk, l);
    }

    /**
     * 获取hash所有键值对
     */
    public static Map<Object, Object> hmget(String key) {
        return redisClient.stringRedisTemplate.opsForHash().entries(key);
    }

    /**
     * hmset命令
     */
    public static void hmset(String key, Map data) {
        redisClient.stringRedisTemplate.opsForHash().putAll(key, data);
    }

    /**
     * hmset命令并设置过期时间
     */
    public static void hmset(String key, Map data, Long seconds) {
        redisClient.stringRedisTemplate.opsForHash().putAll(key, data);
        redisClient.stringRedisTemplate.expire(key, seconds, TimeUnit.SECONDS);
    }

    public static <T> T getJson(String key, Class<T> clazz) {
        Object o = redisClient.stringRedisTemplate.opsForValue().get(key);
        return o == null ? null : JSON.parseObject(String.valueOf(o), clazz);
    }

    /**
     * 批量获取hash字段值
     */
    public static List<String> hmget(String key, Collection<Object> fields) {
        List<Object> result = redisClient.stringRedisTemplate.opsForHash().multiGet(key, fields);
        return result.stream()
                .map(obj -> obj == null ? null : obj.toString())
                .collect(Collectors.toList());
    }

    /**
     * set添加元素
     */
    public static Long sadd(String key, String... values) {
        return redisClient.stringRedisTemplate.opsForSet().add(key, values);
    }

    /**
     * 获取set所有成员
     */
    public static Set<String> members(String key) {
        return redisClient.stringRedisTemplate.opsForSet().members(key);
    }

    /**
     * 移除set元素
     */
    public static Long srem(String key, String... values) {
        return redisClient.stringRedisTemplate.opsForSet().remove(key, values);
    }

    /**
     * zadd命令
     */
    public static void zadd(String key, String value, Double score) {
        redisClient.stringRedisTemplate.opsForZSet().add(key, value, score);
    }

    /**
     * 获取value对应的score
     */
    public static Double score(String key, String value) {
        return redisClient.stringRedisTemplate.opsForZSet().score(key, value);
    }

    /**
     * 返回有序集合指定区间内的成员
     */
    public static Set<String> range(String key, long start, long end) {
        return redisClient.stringRedisTemplate.opsForZSet().range(key, start, end);
    }

    /**
     * 根据key和value移除指定元素
     */
    public static Long zrem(String key, String... values) {
        return redisClient.stringRedisTemplate.opsForZSet().remove(key, values);
    }

    /**
     * 获取list集合
     */
    public static List<String> lrange(String key, long start, long end) {
        return redisClient.stringRedisTemplate.opsForList().range(key, start, end);
    }

    /**
     * rightPush命令
     */
    public static long rightPush(String key, String value) {
        return redisClient.stringRedisTemplate.opsForList().rightPush(key, value);
    }

    /**
     * rightPushAll命令
     */
    public static long rightPushAll(String key, String... values) {
        return redisClient.stringRedisTemplate.opsForList().rightPushAll(key, values);
    }

    /**
     * 删除list中的元素
     */
    public static long lrem(String key, int count, String value) {
        return redisClient.stringRedisTemplate.opsForList().remove(key, count, value);
    }

    /**
     * 删除list中的第一个元素
     */
    public static String leftPop(String key) {
        return redisClient.stringRedisTemplate.opsForList().leftPop(key);
    }

    /**
     * 尝试获取分布式锁
     */
    public static boolean tryGetDistributedLock(String lockKey, String requestId, int expireTime) {
        return redisClient.stringRedisTemplate.opsForValue().setIfAbsent(lockKey, requestId, expireTime, TimeUnit.SECONDS);
    }

    /**
     * 获取队列长度
     */
    public static Long getQueueLength(String queueKey) {
        return redisClient.stringRedisTemplate.opsForList().size(queueKey);
    }

    /**
     * 检查并设置键值（原子操作）
     */
    public static Boolean checkAndSetKeyWithExpiration(String key, String value, long expirationTimeInSeconds) {
        if (expirationTimeInSeconds <= 0) {
            throw new IllegalArgumentException("Expiration time must be a positive integer.");
        }

        String luaScript =
                "if redis.call('EXISTS', KEYS[1]) == 0 then " +
                        "   redis.call('SET', KEYS[1], ARGV[1]); " +
                        "   redis.call('EXPIRE', KEYS[1], ARGV[2]); " +
                        "   return 1; " +
                        "else " +
                        "   return 0; " +
                        "end";

        Long result = redisClient.stringRedisTemplate.execute(new RedisCallback<Long>() {
            @Override
            public Long doInRedis(RedisConnection connection) throws DataAccessException {
                return connection.eval(
                        luaScript.getBytes(),
                        ReturnType.INTEGER,
                        1,
                        key.getBytes(),
                        value.getBytes(),
                        String.valueOf(expirationTimeInSeconds).getBytes()
                );
            }
        });

        return result != null && result > 0;
    }

    public void lockUser(Integer uid) {
        String lockKey = "futures-balance_lock_" + uid;
        long start = System.currentTimeMillis();
        while (Boolean.FALSE.equals(redisClient.stringRedisTemplate.opsForValue().setIfAbsent(lockKey, "user account lock success", 3, TimeUnit.SECONDS))) {
            try {
                Thread.sleep(50);
                if (System.currentTimeMillis() - start > 2000) {
                    throw new RuntimeException("add lock failed");
                }
            } catch (Exception e) {
                throw new RuntimeException("add lock failed");
            }
        }
    }


    public void removeLockUser(Integer uid) {
        String lockKey = "futures-balance_lock_" + uid;
        redisClient.stringRedisTemplate.delete(lockKey);
    }

    /**
     * 读取hash缓存
     *
     * @param key key
     * @return value
     */
    public static List<Object> hgetAll(String key) {
        return redisClient.stringRedisTemplate.opsForHash().values(key);
    }
}
