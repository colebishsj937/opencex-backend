package com.user.util;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import java.util.concurrent.TimeUnit;

/**
 * 常量类
 */
public class Constants {

    // 用户记录token的过期时间（2小时）
    public static final Long TOKEN_TTL = 60 * 60 * 2L;
    
    // app登录失效时间(7天)
    public static final Long APP_LOGIN_EXPIRE_TIME = 60 * 60 * 24 * 7L;
    
    // web登录失效时间(2天)
    public static final Long WEB_LOGIN_EXPIRE_TIME = 60 * 60 * 24 * 2L;
    

    // 验证码过期时间（10分钟）
    public static final Long CHECK_CODE_TTL = 60 * 10L;
    
    // 频繁发送检查时间（60秒）
    public static final Long SEND_CODE_INTERVAL = 60L;
    
    // 登录失败最大次数
    public static final Long MAX_FAILED_COUNT = 5L;
    
    // 验证码长度
    public static final Integer CHECK_CODE_LENGTH = 6;
    
    // 交易所名称
    public static final String EXCHANGE_NAME = "Cybitx";
    
    // 邮箱特殊字符
    public static final String EMAIL_SPECIAL = "@";
    
    // 验证类型标识
    public static final String VERIFY_TYPE_EMAIL = "email";
    public static final String VERIFY_TYPE_GOOGLE = "google";
    
    // 用户语言缓存key格式
    public static final String USER_LANG_KEY = "UPTX:lang:%s";
    
    // 用户通知类型缓存key格式
    public static final String USER_NOTIFY_TYPES_KEY = "UPTX:notifyTypes:%s";
    
    // API登录token的盐
    public static final String API_TOKEN_SALT = "LpCF@%*AZVZC";
    
    // 设备ID请求头
    public static final String DEVICE = "device";
    
    // 手机型号请求头
    public static final String MOBILE_MODEL_CU = "Mobile-Model-CU";
    
    // 时区请求头
    public static final String TIMEZONE = "timezone";
    

}

