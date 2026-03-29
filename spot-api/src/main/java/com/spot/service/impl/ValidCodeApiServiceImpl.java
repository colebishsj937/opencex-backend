package com.spot.service.impl;

import com.spot.service.ValidCodeApiService;
import com.spot.utils.ConfigUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 验证码服务实现类
 */
@Slf4j
@Service
public class ValidCodeApiServiceImpl implements ValidCodeApiService {

    @Autowired(required = false)
    private StringRedisTemplate redisTemplate;

    /**
     * Redis 邮箱验证码 key 前缀
     */
    private static final String REDIS_EMAIL_CODE_PREFIX = "email_code:";
    
    /**
     * Redis 邮箱冻结 key 前缀
     */
    private static final String REDIS_EMAIL_FROZEN_PREFIX = "email_frozen:";
    
    /**
     * Redis 邮箱验证码错误次数 key 前缀
     */
    private static final String REDIS_EMAIL_ERROR_COUNT_PREFIX = "email_error_count:";

    @Override
    public boolean checkEmailValidateCode(String email, String code, String type) {
        if (StringUtils.isBlank(email) || StringUtils.isBlank(code) || StringUtils.isBlank(type)) {
            log.warn("邮箱验证码校验参数为空 - email: {}, code: {}, type: {}", email, code, type);
            return false;
        }

        // 检查白名单
        String emailVerifyWhiteList = ConfigUtils.getStringByKey("sys_conf_email_verify_whitelist");
        if (StringUtils.isNotEmpty(emailVerifyWhiteList)) {
            List<String> emailList = Arrays.asList(StringUtils.split(emailVerifyWhiteList, ",;"));
            if (emailList.contains(email) && "123456".equals(code)) {
                return true;
            }
        }

        // 检查验证开关
        String emailVerifySwitch = ConfigUtils.getStringByKey("sys_conf_email_verify_switch");
        if ("OFF".equals(emailVerifySwitch) && "123456".equals(code)) {
            return true;
        }

        if (redisTemplate == null) {
            log.warn("RedisTemplate 未配置，无法验证邮箱验证码");
            return false;
        }

        try {
            String emailTrim = email.trim();

            // 1. 检查邮箱是否被冻结（24小时）
            String frozenKey = REDIS_EMAIL_FROZEN_PREFIX + emailTrim;
            if (Boolean.TRUE.equals(redisTemplate.hasKey(frozenKey))) {
                log.warn("邮箱 {} 已被冻结，无法验证验证码", emailTrim);
                return false;
            }

            // 2. 获取邮箱验证码
            String redisKey = REDIS_EMAIL_CODE_PREFIX + type + ":" + emailTrim;
            String redisCode = redisTemplate.opsForValue().get(redisKey);

            // 3. 验证码不存在，返回false
            if (StringUtils.isEmpty(redisCode)) {
                log.warn("邮箱 {} 的验证码不存在或已过期", emailTrim);
                return false;
            }

            // 4. 验证码校验
            if (!redisCode.equals(code)) {
                // 验证码错误，立即删除当前验证码
                redisTemplate.delete(redisKey);
                log.warn("邮箱 {} 验证码输入错误，已删除当前验证码", emailTrim);

                // 5. 记录错误次数
                String errorCountKey = REDIS_EMAIL_ERROR_COUNT_PREFIX + emailTrim;
                String errorCountStr = redisTemplate.opsForValue().get(errorCountKey);
                int errorCount = StringUtils.isBlank(errorCountStr) ? 1 : Integer.parseInt(errorCountStr) + 1;

                // 6. 累计输错4次，冻结邮箱24小时
                if (errorCount >= 4) {
                    // 冻结邮箱24小时
                    redisTemplate.opsForValue().set(frozenKey, "1", 24 * 60 * 60, TimeUnit.SECONDS);
                    // 删除错误计数
                    redisTemplate.delete(errorCountKey);
                    log.warn("邮箱 {} 累计输错4次，已冻结24小时", emailTrim);
                } else {
                    // 更新错误次数，设置过期时间为24小时（与冻结时间一致）
                    redisTemplate.opsForValue().set(errorCountKey, String.valueOf(errorCount), 24 * 60 * 60, TimeUnit.SECONDS);
                    log.warn("邮箱 {} 验证码错误次数: {}", emailTrim, errorCount);
                }

                return false;
            }

            // 7. 验证成功，清除错误计数和验证码
            String errorCountKey = REDIS_EMAIL_ERROR_COUNT_PREFIX + emailTrim;
            if (Boolean.TRUE.equals(redisTemplate.hasKey(errorCountKey))) {
                redisTemplate.delete(errorCountKey);
            }
            redisTemplate.delete(redisKey);
            log.info("邮箱 {} 验证码校验成功", emailTrim);

            return true;
        } catch (Exception e) {
            log.error("checkEmailValidateCode Exception - email: {}, code: {}, type: {}", email, code, type, e);
            return false;
        }
    }
}
