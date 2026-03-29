package com.user.util;

import com.alibaba.fastjson.JSON;
import com.exchange.utils.RedisClient;
import com.user.entity.User;
import com.user.enums.ClientType;
import org.apache.commons.lang3.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.util.Random;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 基础服务工具类
 */
public class BaseService {
    
    /**
     * 邮箱验证
     */
    public static boolean emailCheck(String email) {
        if (StringUtils.isBlank(email)) {
            return false;
        }
        String check = "^([a-zA-Z0-9_\\.\\-])+\\@(([a-zA-Z0-9\\-])+\\.)+([a-zA-Z0-9]{2,4})+$";
        Pattern regex = Pattern.compile(check);
        Matcher matcher = regex.matcher(email);
        return matcher.matches();
    }

    /**
     * 创建验证码
     */
    public static String createValidateCode(int length) {
        StringBuilder result = new StringBuilder();
        Random random = new Random();
        for (int i = 0; i < length; i++) {
            int num = random.nextInt(10);
            result.append(String.valueOf(num));
        }
        return result.toString();
    }

    /**
     * 创建token
     */
    public static String createToken(Integer uid) {
        if (uid == null) {
            uid = 1;
        }
        return MD5Util.getMD5(uid.toString() + System.currentTimeMillis() + "user_api_token_salt") 
                + UUID.randomUUID().toString().replaceAll("-", "");
    }

    /**
     * 创建临时token
     */
    public static String createTempToken(String key) {
        return MD5Util.getMD5(key + System.currentTimeMillis() + UUID.randomUUID().toString().replaceAll("-", ""));
    }

    /**
     * 获取客户端类型
     * 先判断 platform 请求头，如果是 ios 或 android，返回 app
     * 否则判断 client-cu 请求头
     */
    public static String getClientType() {
        try {
            ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (servletRequestAttributes == null) {
                return ClientType.PC.getCode();
            }
            HttpServletRequest request = servletRequestAttributes.getRequest();
            
            // 先判断 platform 请求头
            String platform = request.getHeader("platform-cu");
            if (StringUtils.isNotBlank(platform)) {
                String platformLower = platform.toLowerCase();
                if ("ios".equals(platformLower) || "android".equals(platformLower)) {
                    return ClientType.APP.getCode();
                }
            }
            
            // 如果没有 platform 或不是移动端，再判断 client-cu
            String client = request.getHeader("client-cu");
            if (StringUtils.isBlank(client)) {
                client = ClientType.PC.getCode();
            }
            return client;
        } catch (Exception e) {
            return ClientType.PC.getCode();
        }
    }

    /**
     * 获取语言
     * 从请求头 exchange-language 获取，如果没有则从 language-cu 获取，都没有则返回默认值 zh_CN
     */
    public static String getLangKey() {
        try {
            ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (servletRequestAttributes == null) {
                return "zh_CN";
            }
            HttpServletRequest request = servletRequestAttributes.getRequest();
            // 优先从 exchange-language 请求头获取
            String language = request.getHeader("exchange-language");
            // 如果没有，则从 language-cu 请求头获取（兼容旧版本）
            if (StringUtils.isBlank(language)) {
                language = request.getHeader("language-cu");
            }
            if (StringUtils.isBlank(language)) {
                language = "zh_CN";
            }
            return language;
        } catch (Exception e) {
            return "zh_CN";
        }
    }

    /**
     * 从请求中获取用户
     */
    public static User getUser() {
        try {
            ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (servletRequestAttributes == null) {
                return null;
            }
            HttpServletRequest request = servletRequestAttributes.getRequest();
            Object obj = request.getAttribute("user");
            if (obj == null) {
                return null;
            }
            if (obj instanceof String) {
                return JSON.parseObject((String) obj, User.class);
            }
            return (User) obj;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 获取请求头中的token
     */
    public static String getToken() {
        try {
            ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (servletRequestAttributes == null) {
                return null;
            }
            HttpServletRequest request = servletRequestAttributes.getRequest();
            return request.getHeader("token-cu");
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 检查CMS验证是否通过（邮箱或谷歌验证，一个通过则通过）
     * 前端会调用CMS的验证接口，验证成功后会在Redis中存储验证通过的key
     * 业务代码只需检查该key是否存在即可
     * 
     * @param sceneType 场景类型（如：email_register_login）
     * @param uid 用户ID（注册时可为null）
     * @param email 邮箱地址
     * @return true表示验证通过，false表示未验证
     */
    public static boolean cmsCheck(String sceneType, Integer uid, String email) {
        // 检查邮箱验证和谷歌验证，只要有一个通过就返回true
        String emailKey = generateVerifyPassedKey(Constants.VERIFY_TYPE_EMAIL, sceneType, uid, email);
        String googleKey = generateVerifyPassedKey(Constants.VERIFY_TYPE_GOOGLE, sceneType, uid, null);

        boolean emailExists = RedisClient.existsKey(emailKey);
        boolean googleExists = RedisClient.existsKey(googleKey);
        
        // 调用后删除缓存（一次性使用）
        if (emailExists || googleExists) {
            RedisClient.deleteKey(emailKey);
            RedisClient.deleteKey(googleKey);
        }
        return emailExists || googleExists;
    }

    /**
     * 生成验证通过的Redis key
     * 格式：verify:passed:{verifyType}:{sceneType}:{userId}:{email}
     *
     * @param verifyType 验证类型：email 或 google
     * @param sceneType  场景类型
     * @param userId     用户ID
     * @param email      邮箱地址（邮箱验证时必填，谷歌验证时为null）
     */
    private static String generateVerifyPassedKey(String verifyType, String sceneType, Integer userId, String email) {
        StringBuilder key = new StringBuilder(RedisPrefix.VERIFY_PASSED_KEY_PREFIX);
        key.append(verifyType).append(":").append(sceneType);
        if (userId != null) {
            key.append(":").append(userId);
        }
        if (StringUtils.isNotBlank(email)) {
            key.append(":").append(email.trim());
        }
        return key.toString();
    }
    
    /**
     * 获取客户端IP地址
     */
    public static String getClientRemoteIp() {
        try {
            ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (servletRequestAttributes == null) {
                return null;
            }
            HttpServletRequest request = servletRequestAttributes.getRequest();
            String ip = request.getHeader("X-Original-Forwarded-For");
            if (StringUtils.isBlank(ip) || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getHeader("X-Forwarded-For");
            }
            if (StringUtils.isBlank(ip) || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getRemoteAddr();
            }
            if (StringUtils.isBlank(ip) || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getHeader("Proxy-Client-IP");
            }
            if (StringUtils.isBlank(ip) || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getHeader("WL-Proxy-Client-IP");
            }
            if (StringUtils.isBlank(ip) || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getHeader("HTTP_CLIENT_IP");
            }
            if (StringUtils.isBlank(ip) || "unknown".equalsIgnoreCase(ip)) {
                ip = request.getHeader("HTTP_X_FORWARDED_FOR");
            }
            if (StringUtils.isNotBlank(ip) && ip.contains(",")) {
                String[] ips = ip.split(",");
                if (ips.length > 0) {
                    ip = ips[0].trim();
                }
            }
            return ip == null ? null : ip.replaceAll("\\s*", "");
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 获取设备ID
     */
    public static String getDeviceId() {
        try {
            ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (servletRequestAttributes == null) {
                return null;
            }
            HttpServletRequest request = servletRequestAttributes.getRequest();
            return request.getHeader(Constants.DEVICE);
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 获取手机类型
     */
    public static String getMobileType() {
        try {
            ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (servletRequestAttributes == null) {
                return null;
            }
            HttpServletRequest request = servletRequestAttributes.getRequest();
            return request.getHeader(Constants.MOBILE_MODEL_CU);
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 获取时区
     */
    public static String getTimeZone() {
        try {
            ServletRequestAttributes servletRequestAttributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (servletRequestAttributes == null) {
                return null;
            }
            HttpServletRequest request = servletRequestAttributes.getRequest();
            return request.getHeader(Constants.TIMEZONE);
        } catch (Exception e) {
            return null;
        }
    }
    
    /**
     * 根据时区获取当前时间
     */
    public static java.time.LocalDateTime getCurrentTimeInTimezone(String timezone) {
        try {
            if (StringUtils.isNotBlank(timezone)) {
                timezone = timezone.trim();
                
                // 处理 UTC 或 GMT 开头的时区，如 UTC+8, UTC-5, GMT+8 等
                if (timezone.toUpperCase().startsWith("UTC") || timezone.toUpperCase().startsWith("GMT")) {
                    String prefix = timezone.toUpperCase().startsWith("UTC") ? "UTC" : "GMT";
                    String offsetStr = timezone.substring(prefix.length()).trim();
                    
                    if (offsetStr.startsWith("+")) {
                        // UTC+8 或 UTC+08:00
                        String hoursStr = offsetStr.substring(1);
                        if (hoursStr.contains(":")) {
                            hoursStr = hoursStr.substring(0, hoursStr.indexOf(":"));
                        }
                        int offsetHours = Integer.parseInt(hoursStr);
                        // UTC+8 表示比 UTC 快 8 小时，获取该时区的当前时间
                        java.time.ZoneOffset zoneOffset = java.time.ZoneOffset.ofHours(offsetHours);
                        return java.time.LocalDateTime.now(zoneOffset);
                    } else if (offsetStr.startsWith("-")) {
                        // UTC-5 或 UTC-05:00
                        String hoursStr = offsetStr.substring(1);
                        if (hoursStr.contains(":")) {
                            hoursStr = hoursStr.substring(0, hoursStr.indexOf(":"));
                        }
                        int offsetHours = Integer.parseInt(hoursStr);
                        // UTC-5 表示比 UTC 慢 5 小时，获取该时区的当前时间
                        java.time.ZoneOffset zoneOffset = java.time.ZoneOffset.ofHours(-offsetHours);
                        return java.time.LocalDateTime.now(zoneOffset);
                    }
                } else {
                    // 尝试作为 ZoneId 解析，如 "Asia/Shanghai", "America/New_York" 等
                    try {
                        java.time.ZoneId zoneId = java.time.ZoneId.of(timezone);
                        return java.time.LocalDateTime.now(zoneId);
                    } catch (Exception e) {
                        // 解析失败，使用默认时区
                    }
                }
            }
        } catch (Exception e) {
            // 解析失败，使用默认时区
        }
        // 默认返回系统默认时区的时间
        return java.time.LocalDateTime.now();
    }
}

