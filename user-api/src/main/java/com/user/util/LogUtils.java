package com.user.util;

import org.apache.commons.lang3.StringUtils;

/**
 * 日志工具类 - 用于脱敏处理
 */
public class LogUtils {
    
    /**
     * 脱敏邮箱
     * @param email 邮箱
     * @return 脱敏后的邮箱
     */
    public static String maskEmail(String email) {
        if (StringUtils.isBlank(email)) {
            return "***";
        }
        int atIndex = email.indexOf("@");
        if (atIndex <= 0) {
            return "***";
        }
        String prefix = email.substring(0, atIndex);
        String suffix = email.substring(atIndex);
        if (prefix.length() <= 2) {
            return "***" + suffix;
        }
        return prefix.substring(0, 2) + "***" + suffix;
    }
    
    /**
     * 脱敏验证码
     * @param code 验证码
     * @return 脱敏后的验证码
     */
    public static String maskCode(String code) {
        if (StringUtils.isBlank(code)) {
            return "***";
        }
        if (code.length() <= 2) {
            return "***";
        }
        return code.substring(0, 1) + "***" + code.substring(code.length() - 1);
    }
    
    /**
     * 脱敏手机号
     * @param mobile 手机号
     * @return 脱敏后的手机号
     */
    public static String maskMobile(String mobile) {
        if (StringUtils.isBlank(mobile)) {
            return "***";
        }
        if (mobile.length() <= 4) {
            return "***";
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }
}

