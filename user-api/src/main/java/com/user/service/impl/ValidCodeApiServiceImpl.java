package com.user.service.impl;

import com.exchange.utils.RedisClient;
import com.user.entity.User;
import com.user.service.ValidCodeApiService;
import com.user.util.RedisPrefix;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 验证码服务实现
 */
@Slf4j
@Service
public class ValidCodeApiServiceImpl implements ValidCodeApiService {
    
    /**
     * 邮箱验证码校验
     * Verification Email code
     * @param email 邮箱
     * @param code 验证码
     * @param type 操作类型
     * @return 是否验证通过
     */
    @Override
    public boolean checkEmailValidateCode(String email, String code, String type) {
        try {
            String emailTrim = email.trim();
            
            // 1. 检查邮箱是否被冻结（24小时）
            String frozenKey = RedisPrefix.EMAIL_FROZEN + emailTrim;
            if (RedisClient.existsKey(frozenKey)) {
                log.warn("邮箱 {} 已被冻结，无法验证验证码", emailTrim);
                return false;
            }
            
            // 2. 获取邮箱验证码
            String redisKey = RedisPrefix.REDIS_PRE_KEY + type + emailTrim;
            String redisCode = RedisClient.getString(redisKey);
            
            // 3. 验证码不存在，返回false
            if (StringUtils.isEmpty(redisCode)) {
                log.warn("邮箱 {} 的验证码不存在或已过期", emailTrim);
                return false;
            }
            
            // 4. 验证码校验
            if (!redisCode.equals(code)) {
                // 验证码错误，立即删除当前验证码
                RedisClient.deleteKey(redisKey);
                log.warn("邮箱 {} 验证码输入错误，已删除当前验证码", emailTrim);
                
                // 5. 记录错误次数
                String errorCountKey = RedisPrefix.EMAIL_CODE_ERROR_COUNT + emailTrim;
                String errorCountStr = RedisClient.getString(errorCountKey);
                int errorCount = StringUtils.isBlank(errorCountStr) ? 1 : Integer.parseInt(errorCountStr) + 1;
                
                // 6. 累计输错4次，冻结邮箱24小时
                if (errorCount >= 4) {
                    // 冻结邮箱24小时
                    RedisClient.setAndExpire(frozenKey, "1", 24 * 60 * 60L, TimeUnit.SECONDS);
                    // 删除错误计数
                    RedisClient.deleteKey(errorCountKey);
                    log.warn("邮箱 {} 累计输错4次，已冻结24小时", emailTrim);
                } else {
                    // 更新错误次数，设置过期时间为24小时（与冻结时间一致）
                    RedisClient.setAndExpire(errorCountKey, String.valueOf(errorCount), 24 * 60 * 60L, TimeUnit.SECONDS);
                    log.warn("邮箱 {} 验证码错误次数: {}", emailTrim, errorCount);
                }
                
                return false;
            }
            
            // 7. 验证成功，清除错误计数和验证码
            String errorCountKey = RedisPrefix.EMAIL_CODE_ERROR_COUNT + emailTrim;
            if (RedisClient.existsKey(errorCountKey)) {
                RedisClient.deleteKey(errorCountKey);
            }
            RedisClient.deleteKey(redisKey);
            log.info("邮箱 {} 验证码校验成功", emailTrim);
            
            return true;
        } catch (Exception e) {
            log.error("checkEmailValidateCode Exception = {}", e);
        }
        return false;
    }

    /**
     * 修改成功，根据配置冻结提现
     * 简化版本：固定冻结48小时
     * @param user 用户
     */
    @Override
    public void lockWithdraw(User user) {
        // 简化处理：固定冻结48小时
        // 如果需要配置化，可以后续添加配置读取逻辑
        String lockKey = "update_safe_set_lock_" + user.getId();
        RedisClient.setAndExpire(lockKey, user.getId().toString(), 48 * 60 * 60L, TimeUnit.SECONDS);
        log.info("用户 {} 修改安全设置，冻结提现48小时", user.getId());
    }
}

