package com.user.util;

/**
 * Redis Key前缀常量
 */
public class RedisPrefix {
    // 用户登录失败次数缓存Key前缀
    public static final String USER_LOGIN_FAILED_KEY_PREFIX = "user_login_failed_";
    
    // redis 邮箱验证码key 前缀
    public static final String REDIS_PRE_KEY = "api.user.validcode.";
    
    // 注册
    public static String REGISTER_KEY = "register_key_";
    
    // 登录token，对应的user的key
    public static final String TOKEN_USER = "user_";
    
    // 登录token，test状态的key
    public static final String TOKEN_TEST = "user_test_";
    
    // 登录token，记录应登录的用户的token
    public static final String USER_TOKEN_LIST = "user_token_list_";
    
    // 邮箱验证码错误次数计数key前缀
    public static final String EMAIL_CODE_ERROR_COUNT = "api.user.email.code.error.count.";
    
    // 邮箱冻结key前缀（24小时冻结）
    public static final String EMAIL_FROZEN = "api.user.email.frozen.";
    
    // CMS验证通过标记key前缀
    public static final String VERIFY_PASSED_KEY_PREFIX = "verify:passed:";
    
    // 找回密码token前缀
    public static final String TOKEN_FIND_PASSWORD = "token_find_password_";
    
    // 找回密码用户ID缓存key前缀
    public static final String FIND_PASSWORD = "find_password_";
}

