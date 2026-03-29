package com.exchange.permissions.interceptor;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.exchange.permissions.enums.CommonConstantEnum;
import com.exchange.permissions.enums.ConfigValueEnum;
import com.exchange.permissions.enums.ErrorMessageEnum;
import com.exchange.permissions.enums.HeaderNameEnum;
import com.exchange.permissions.enums.RedisKeyEnum;
import com.exchange.permissions.enums.ResponseFieldEnum;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Token拦截器
 * 拦截所有请求，验证exchange-token并记录活跃用户
 * 
 * @author Exchange
 */
@Slf4j
@Component
public class TokenInterceptor implements HandlerInterceptor {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    // Token缓存，避免频繁访问Redis
    private static final Cache<String, Boolean> USER_TOKEN_CACHE = Caffeine.newBuilder()
            .expireAfterWrite(ConfigValueEnum.TOKEN_CACHE_EXPIRE_MINUTES.getIntValue(), TimeUnit.MINUTES)
            .build();

    // Token刷新时间缓存，记录上次刷新token过期时间的时间戳（毫秒）
    // 避免频繁刷新Redis中token的过期时间，每1分钟最多刷新一次
    private static final Cache<String, Long> TOKEN_REFRESH_TIME_CACHE = Caffeine.newBuilder()
            .expireAfterWrite(ConfigValueEnum.TOKEN_CACHE_EXPIRE_MINUTES.getIntValue(), TimeUnit.MINUTES)
            .build();

    /**
     * Token名称，默认从header中获取
     */
    private String tokenHeaderName = HeaderNameEnum.EXCHANGE_TOKEN.getValue();

    /**
     * 用户信息在Redis中的key前缀
     */
    private String userTokenPrefix = RedisKeyEnum.USER_TOKEN_PREFIX.getValue();

    /**
     * 用户活跃时间key
     */
    private String userActiveTimeKey = RedisKeyEnum.USER_ACTIVE_TIME.getValue();

    /**
     * 用户活跃时间过期时间（小时）
     */
    private long activeTimeExpireHours = ConfigValueEnum.ACTIVE_TIME_EXPIRE_HOURS.getLongValue();

    /**
     * 用户信息在请求中的属性名
     */
    private String userAttributeName = CommonConstantEnum.USER_ATTRIBUTE_NAME.getValue();

    /**
     * 请求时间header名称
     */
    private String requestTimeHeaderName = HeaderNameEnum.REQUEST_TIME.getValue();
    
    /**
     * 时区header名称
     */
    private String timezoneHeaderName = HeaderNameEnum.TIMEZONE.getValue();

    /**
     * 请求时间允许的最大偏差（毫秒），默认10秒
     */
    private long requestTimeMaxDeviation = ConfigValueEnum.REQUEST_TIME_MAX_DEVIATION_MS.getLongValue();

    /**
     * 是否启用请求时间验证
     * 可通过配置文件配置：exchange.permissions.request-time-validation.enabled，默认 false
     */
    @Value("${exchange.permissions.request-time-validation.enabled:false}")
    private boolean requestTimeValidationEnabled;

    /**
     * 签名header名称
     */
    private String signHeaderName = HeaderNameEnum.SIGN.getValue();

    /**
     * 完全排除的路径列表（不进行任何拦截，包括 token 和 sign 验证）
     * 这些路径会跳过所有校验，直接放行
     */
    private List<String> excludePaths = new ArrayList<>();

    /**
     * Token验证排除的路径列表
     * 这些路径不需要验证token，但仍需要验证sign
     */
    private List<String> tokenExcludePaths = new ArrayList<>();

    /**
     * Sign验证排除的路径列表
     * 这些路径不需要验证sign，但仍需要验证token
     */
    private List<String> signExcludePaths = new ArrayList<>();

    /**
     * 请求时间验证排除的路径列表
     * 这些路径即使开启了请求时间验证，也不需要校验请求时间参数
     * 可通过配置文件配置：exchange.permissions.request-time-validation.exclude-paths
     */
    private List<String> requestTimeExcludePaths = new ArrayList<>();

    /**
     * 最小签名版本号，低于此版本的接口不需要签名验证
     * 默认值：10（v10）
     * 可通过配置文件 exchange.permissions.min-sign-version 配置
     */
    private int minSignVersion = ConfigValueEnum.MIN_SIGN_VERSION.getIntValue();

    /**
     * 路径匹配器
     */
    private static final AntPathMatcher pathMatcher = new AntPathMatcher();

    /**
     * 请求防抖key前缀
     */
    private String requestDebouncePrefix = RedisKeyEnum.REQUEST_DEBOUNCE_PREFIX.getValue();

    /**
     * 是否启用请求防抖
     * 可通过配置文件配置：exchange.permissions.debounce.enabled，默认 false
     */
    @Value("${exchange.permissions.debounce.enabled:false}")
    private boolean debounceEnabled;

    /**
     * 请求防抖排除的路径列表
     * 这些路径不需要进行防抖检查
     * 可通过配置文件配置：exchange.permissions.debounce.exclude-paths
     */
    private List<String> debounceExcludePaths = new ArrayList<>();

    /**
     * 请求防抖锁的过期时间（秒），默认30秒
     * 可通过配置文件配置：exchange.permissions.debounce.lock-expire-seconds
     */
    @Value("${exchange.permissions.debounce.lock-expire-seconds:30}")
    private long debounceLockExpireSeconds;

    /**
     * 设置完全排除的路径（不进行任何拦截）
     */
    public void setExcludePaths(List<String> excludePaths) {
        this.excludePaths = excludePaths != null ? excludePaths : new ArrayList<>();
    }

    /**
     * 设置Token验证排除的路径
     */
    public void setTokenExcludePaths(List<String> tokenExcludePaths) {
        this.tokenExcludePaths = tokenExcludePaths != null ? tokenExcludePaths : new ArrayList<>();
    }

    /**
     * 设置Sign验证排除的路径
     */
    public void setSignExcludePaths(List<String> signExcludePaths) {
        this.signExcludePaths = signExcludePaths != null ? signExcludePaths : new ArrayList<>();
    }

    /**
     * 设置请求时间验证排除的路径
     */
    public void setRequestTimeExcludePaths(List<String> requestTimeExcludePaths) {
        this.requestTimeExcludePaths = requestTimeExcludePaths != null ? requestTimeExcludePaths : new ArrayList<>();
    }

    /**
     * 设置请求防抖排除的路径
     */
    public void setDebounceExcludePaths(List<String> debounceExcludePaths) {
        this.debounceExcludePaths = debounceExcludePaths != null ? debounceExcludePaths : new ArrayList<>();
    }

    /**
     * 设置最小签名版本号
     *
     * @param minSignVersion 最小签名版本号（数字，例如 10 表示 v10）
     */
    public void setMinSignVersion(Integer minSignVersion) {
        if (minSignVersion != null && minSignVersion > 0) {
            this.minSignVersion = minSignVersion;
            log.info("最小签名版本号已设置为: v{}", minSignVersion);
        }
    }

    /**
     * 判断路径是否匹配排除列表
     */
    private boolean isPathExcluded(String requestURI, List<String> excludePaths) {
        if (excludePaths == null || excludePaths.isEmpty()) {
            return false;
        }
        for (String pattern : excludePaths) {
            if (pathMatcher.match(pattern.trim(), requestURI)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 从请求路径中提取版本号（第一个路径参数）
     * 例如：/api/v10/user/info -> v10
     *      /v10/user/info -> v10
     *      /api/v1/user/info -> v1
     * 
     * @param requestURI 请求URI
     * @return 版本号字符串，如果未找到则返回 null
     */
    private String extractVersionFromPath(String requestURI) {
        if (!StringUtils.hasText(requestURI)) {
            return null;
        }

        // 移除开头的斜杠并分割路径
        String pathSeparator = CommonConstantEnum.PATH_SEPARATOR.getValue();
        String path = requestURI.startsWith(pathSeparator) ? requestURI.substring(1) : requestURI;
        String[] pathSegments = path.split(pathSeparator);

        // 查找第一个符合版本号格式的路径段（v开头+数字）
        String versionPrefix = CommonConstantEnum.VERSION_PREFIX.getValue();
        for (String segment : pathSegments) {
            if (segment != null && segment.length() > 1 && segment.toLowerCase().startsWith(versionPrefix)) {
                // 检查是否是版本号格式（v + 数字）
                String versionPart = segment.substring(1);
                try {
                    // 尝试解析数字部分，如果能解析说明是版本号
                    Integer.parseInt(versionPart);
                    return segment.toLowerCase();
                } catch (NumberFormatException e) {
                    // 不是数字，继续查找下一个
                    continue;
                }
            }
        }

        return null;
    }

    /**
     * 判断是否需要进行签名验证
     * 只有配置的最小签名版本及以上版本才进行 sign 验证
     * 
     * @param version 版本号字符串，例如 "v10", "v11", "v1" 等
     * @return true 如果版本号 >= 配置的最小签名版本，false 否则
     */
    private boolean shouldValidateSign(String version) {
        if (version == null || version.length() < 2) {
            // 如果没有版本号或格式不正确，默认不进行签名验证
            return false;
        }

        try {
            // 提取版本号数字部分
            String versionNumberStr = version.substring(1);
            int versionNumber = Integer.parseInt(versionNumberStr);
            
            // 只有配置的最小签名版本及以上才进行签名验证
            return versionNumber >= minSignVersion;
        } catch (NumberFormatException e) {
            log.warn("版本号格式错误: {}", version);
            return false;
        }
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        String requestURI = request.getRequestURI();
        String language = request.getHeader(HeaderNameEnum.EXCHANGE_LANGUAGE.getValue());
        
        // 首先检查是否在完全排除列表中，如果是则直接放行，跳过所有校验
        if (isPathExcluded(requestURI, excludePaths)) {
            log.debug("路径在完全排除列表中，跳过所有校验: {}", requestURI);
            return true;
        }
        
        // 验证请求时间（根据配置判断是否启用，并检查是否在排除列表中）
        if (requestTimeValidationEnabled) {
            // 检查当前路径是否在请求时间验证排除列表中
            if (!isPathExcluded(requestURI, requestTimeExcludePaths)) {
                if (!validateRequestTime(request)) {
                    return handleRequestTimeout(response, language);
                }
            }
        }

        // 判断是否需要验证签名
        boolean needSignValidation = !isPathExcluded(requestURI, signExcludePaths);
        if (needSignValidation) {
            // 检查版本号，只有配置的最小签名版本及以上才进行 sign 验证
            String version = extractVersionFromPath(requestURI);
            if (shouldValidateSign(version)) {
                // 验证签名
                if (!validateSign(request)) {
                    return handleInvalidSign(response, language);
                }
            }
        }

        // 判断是否需要验证token
        boolean needTokenValidation = !isPathExcluded(requestURI, tokenExcludePaths);
        String userId = null;
        if (needTokenValidation) {
            // 获取token
            String token = getToken(request);

            if (!StringUtils.hasText(token)) {
                return handleUnauthorized(response, language);
            }

            // 验证token并记录活跃用户
            if (!validateTokenAndRecordActiveUser(token, request)) {
                return handleUnauthorized(response, language);
            }

            // 从请求属性中获取用户信息，用于防抖
            String userInfo = (String) request.getAttribute(userAttributeName);
            if (StringUtils.hasText(userInfo)) {
                userId = extractUserId(userInfo);
            }
        }

        // 请求防抖检查（需要用户已登录）
        if (debounceEnabled && StringUtils.hasText(userId)) {
            // 检查当前路径是否在防抖排除列表中
            if (!isPathExcluded(requestURI, debounceExcludePaths)) {
                if (!checkAndLockRequest(userId, requestURI, request)) {
                    return handleDuplicateRequest(language, response);
                }
            }
        }

        return true;
    }

    /**
     * 验证签名
     * 将 exchange-client,exchange-token,exchange-language,exchange-path,requestTime 用逗号连接后MD5
     * 注意：exchange-token 可以为空
     */
    private boolean validateSign(HttpServletRequest request) {
        try {
            // 获取各个header字段
            String exchangeClient = request.getHeader(HeaderNameEnum.EXCHANGE_CLIENT.getValue());
            String exchangeToken = request.getHeader(HeaderNameEnum.EXCHANGE_TOKEN.getValue());
            String exchangeLanguage = request.getHeader(HeaderNameEnum.EXCHANGE_LANGUAGE.getValue());
            String exchangePath = request.getHeader(HeaderNameEnum.EXCHANGE_PATH.getValue());
            String requestTime = request.getHeader(requestTimeHeaderName);

            // 检查必需的字段是否存在（exchange-token 可以为空）
            if (!StringUtils.hasText(exchangeClient) ||
                !StringUtils.hasText(exchangeLanguage) ||
                !StringUtils.hasText(exchangePath) ||
                !StringUtils.hasText(requestTime)) {
                log.warn("签名验证失败：缺少必需的header字段");
                return false;
            }

            // 如果 token 为空，使用空字符串（token 在签名验证时可以为空）
            if (!StringUtils.hasText(exchangeToken)) {
                exchangeToken = CommonConstantEnum.EMPTY_STRING.getValue();
            }

            // 用逗号连接各个字段的值
            String separator = CommonConstantEnum.SIGN_FIELD_SEPARATOR.getValue();
            String signString = exchangeClient + separator + exchangeToken + separator + exchangeLanguage + separator + exchangePath + separator + requestTime;

            // 计算MD5
            String calculatedSign = md5(signString);

            // 获取请求头中的sign
            String requestSign = request.getHeader(signHeaderName);

            if (!StringUtils.hasText(requestSign)) {
                log.warn("签名验证失败：请求头缺少sign字段");
                return false;
            }

            // 比较签名（忽略大小写）
            boolean isValid = calculatedSign.equalsIgnoreCase(requestSign.trim());

            if (!isValid) {
                log.warn("签名验证失败：calculatedSign={}, requestSign={}, signString={}",
                        calculatedSign, requestSign, signString);
            } else {
                log.debug("签名验证通过");
            }

            return isValid;

        } catch (Exception e) {
            log.error("验证签名失败", e);
            return false;
        }
    }

    /**
     * 计算字符串的MD5值
     */
    private String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance(CommonConstantEnum.MD5_ALGORITHM.getValue());
            byte[] messageDigest = md.digest(input.getBytes());
            
            // 转换为16进制字符串
            StringBuilder hexString = new StringBuilder();
            int hexMask = ConfigValueEnum.HEX_MASK.getIntValue();
            for (byte b : messageDigest) {
                String hex = Integer.toHexString(hexMask & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            log.error(ErrorMessageEnum.MD5_ALGORITHM_UNAVAILABLE.getValue(), e);
            throw new RuntimeException(ErrorMessageEnum.MD5_ALGORITHM_UNAVAILABLE.getValue(), e);
        }
    }

    /**
     * 验证请求时间
     * 检查请求头中的requestTime是否在允许的时间范围内
     * 如果请求头中有timezone，则使用时区进行时间转换后比较
     */
    private boolean validateRequestTime(HttpServletRequest request) {
        try {
            String requestTimeStr = request.getHeader(requestTimeHeaderName);
            
            if (!StringUtils.hasText(requestTimeStr)) {
                log.warn("请求缺少requestTime header");
                return false;
            }

            // 解析请求时间（毫秒时间戳）
            long requestTime;
            try {
                requestTime = Long.parseLong(requestTimeStr.trim());
            } catch (NumberFormatException e) {
                log.warn("请求时间格式错误: {}", requestTimeStr);
                return false;
            }

            // 获取当前时间（毫秒）
            long currentTime = System.currentTimeMillis();
            
            // 检查是否有时区header
            String timezoneStr = request.getHeader(timezoneHeaderName);
            if (StringUtils.hasText(timezoneStr)) {
                try {
                    // 如果有时区，使用时区进行时间转换
                    java.util.TimeZone timezone = java.util.TimeZone.getTimeZone(timezoneStr.trim());
                    
                    // 将请求时间戳转换为指定时区的本地时间
                    java.util.Calendar requestCalendar = java.util.Calendar.getInstance(timezone);
                    requestCalendar.setTimeInMillis(requestTime);
                    
                    // 将当前时间戳转换为指定时区的本地时间
                    java.util.Calendar currentCalendar = java.util.Calendar.getInstance(timezone);
                    currentCalendar.setTimeInMillis(currentTime);
                    
                    // 计算两个时区本地时间的差值（毫秒）
                    // 注意：这里比较的是在相同时区下的时间差
                    long timeDifference = Math.abs(currentTime - requestTime);
                    
                    log.debug("使用时区验证请求时间: timezone={}, requestTime={}, currentTime={}, difference={}ms",
                            timezone.getID(), requestTime, currentTime, timeDifference);
                    
                    // 检查时间差是否超过允许的最大偏差
                    if (timeDifference > requestTimeMaxDeviation) {
                        log.warn("请求时间超出允许范围（使用时区）: timezone={}, requestTime={}, currentTime={}, difference={}ms, maxDeviation={}ms",
                                timezone.getID(), requestTime, currentTime, timeDifference, requestTimeMaxDeviation);
                        return false;
                    }
                    
                    log.debug("请求时间验证通过（使用时区）: timezone={}, requestTime={}, currentTime={}, difference={}ms",
                            timezone.getID(), requestTime, currentTime, timeDifference);
                    
                    return true;
                } catch (Exception e) {
                    log.warn("时区解析失败，使用默认时区验证: timezone={}, error={}", timezoneStr, e.getMessage());
                    // 时区解析失败，继续使用默认方式验证
                }
            }

            // 没有时区或时区解析失败，使用默认方式验证（UTC时间戳比较）
            // 计算时间差（绝对值）
            long timeDifference = Math.abs(currentTime - requestTime);

            // 检查时间差是否超过允许的最大偏差
            if (timeDifference > requestTimeMaxDeviation) {
                log.warn("请求时间超出允许范围: requestTime={}, currentTime={}, difference={}ms, maxDeviation={}ms",
                        requestTime, currentTime, timeDifference, requestTimeMaxDeviation);
                return false;
            }

            log.debug("请求时间验证通过: requestTime={}, currentTime={}, difference={}ms",
                    requestTime, currentTime, timeDifference);

            return true;

        } catch (Exception e) {
            log.error("验证请求时间失败", e);
            return false;
        }
    }

    /**
     * 获取token
     */
    protected String getToken(HttpServletRequest request) {
        return request.getHeader(tokenHeaderName);
    }

    /**
     * 验证token并记录活跃用户
     */
    private boolean validateTokenAndRecordActiveUser(String token, HttpServletRequest request) {
        try {
            // 从Redis中获取token对应的用户信息
            String userInfoKey = userTokenPrefix + token;
            String userInfo = stringRedisTemplate.opsForValue().get(userInfoKey);

            if (!StringUtils.hasText(userInfo)) {
                log.warn("Token无效或已过期: {}", token);
                return false;
            }

            // 将用户信息存储到请求属性中，供后续使用
            request.setAttribute(userAttributeName, userInfo);

            // 判断是否需要更新活跃用户
            Boolean cached = USER_TOKEN_CACHE.getIfPresent(token);
            if (cached == null) {
                // 获取当前时间的10位时间戳 (秒级)
                long currentTimeSeconds = System.currentTimeMillis() / ConfigValueEnum.MILLIS_TO_SECONDS.getLongValue();
                String timestamp = String.valueOf(currentTimeSeconds);

                // 解析用户ID（假设用户信息是JSON格式，包含id字段）
                String userId = extractUserId(userInfo);
                if (StringUtils.hasText(userId)) {
                    log.debug("Recording user active time: uid={}, timestamp={}, token={}", userId, timestamp, token);

                    // 为每个用户创建独立的key来存储活跃时间，并设置过期时间
                    String userActiveKey = userActiveTimeKey + CommonConstantEnum.REDIS_KEY_SEPARATOR.getValue() + userId;
                    stringRedisTemplate.opsForValue().set(userActiveKey, timestamp, activeTimeExpireHours, TimeUnit.HOURS);

                    // HSET user_active_time uid timestamp
                    stringRedisTemplate.opsForHash().put(userActiveTimeKey, userId, timestamp);

                    // 为Hash设置过期时间
                    stringRedisTemplate.expire(userActiveTimeKey, activeTimeExpireHours, TimeUnit.HOURS);
                }

                USER_TOKEN_CACHE.put(token, true);
            }

            // 刷新token的过期时间（滑动过期机制：只要有有效请求，token就不会过期）
            // 使用独立的缓存控制刷新频率，避免频繁访问Redis，每1分钟最多刷新一次
            Long lastRefreshTime = TOKEN_REFRESH_TIME_CACHE.getIfPresent(token);
            long currentTime = System.currentTimeMillis();
            long refreshInterval = 60 * 1000L; // 1分钟的毫秒数
            
            if (lastRefreshTime == null || (currentTime - lastRefreshTime) >= refreshInterval) {
                // 根据 exchange-client 请求头设置不同的过期时间
                String exchangeClient = request.getHeader(HeaderNameEnum.EXCHANGE_CLIENT.getValue());
                // 默认1天
                long expireTime = 1;
                TimeUnit timeUnit = TimeUnit.DAYS;
                String expireTimeDesc = "1天";
                if (exchangeClient != null && "app".equalsIgnoreCase(exchangeClient.trim())) {
                    // 如果是app端：过期时间7天
                    expireTime = 7;
                    expireTimeDesc = "7天";
                }
                stringRedisTemplate.expire(userInfoKey, expireTime, timeUnit);
                TOKEN_REFRESH_TIME_CACHE.put(token, currentTime);
                log.debug("Token过期时间已刷新: token={}, exchange-client={}, expireTime={}", 
                        token, exchangeClient, expireTimeDesc);
            }

            return true;

        } catch (Exception e) {
            log.error("验证token并记录活跃用户失败: {}", token, e);
            return false;
        }
    }

    /**
     * 从用户信息中提取用户ID
     * 默认从JSON中提取id字段，子类可以重写此方法
     */
    protected String extractUserId(String userInfo) {
        try {
            JSONObject jsonObject = JSONObject.parseObject(userInfo);
            Object id = jsonObject.get(CommonConstantEnum.JSON_FIELD_ID.getValue());
            return id != null ? id.toString() : null;
        } catch (Exception e) {
            log.warn("解析用户信息失败，无法提取用户ID: {}", userInfo, e);
            return null;
        }
    }

    /**
     * 处理未授权请求
     */
    private boolean handleUnauthorized(HttpServletResponse response, String language) throws IOException {
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(CommonConstantEnum.CONTENT_TYPE_JSON.getValue());

        Map<String, Object> result = new HashMap<>();
        result.put(ResponseFieldEnum.CODE.getValue(), HttpServletResponse.SC_UNAUTHORIZED);
        result.put(ResponseFieldEnum.MESSAGE.getValue(), getLocalizedMessage(language, ErrorMessageEnum.UNAUTHORIZED));
        result.put(ResponseFieldEnum.SUCCESS.getValue(), false);
        result.put(ResponseFieldEnum.DATA.getValue(), null);

        response.getWriter().write(JSON.toJSONString(result));
        return false;
    }

    /**
     * 处理请求超时
     */
    private boolean handleRequestTimeout(HttpServletResponse response, String language) throws IOException {
        response.setStatus(HttpServletResponse.SC_REQUEST_TIMEOUT);
        response.setContentType(CommonConstantEnum.CONTENT_TYPE_JSON.getValue());

        Map<String, Object> result = new HashMap<>();
        result.put(ResponseFieldEnum.CODE.getValue(), HttpServletResponse.SC_REQUEST_TIMEOUT);
        result.put(ResponseFieldEnum.MESSAGE.getValue(), getLocalizedMessage(language, ErrorMessageEnum.REQUEST_TIMEOUT));
        result.put(ResponseFieldEnum.SUCCESS.getValue(), false);
        result.put(ResponseFieldEnum.DATA.getValue(), null);

        response.getWriter().write(JSON.toJSONString(result));
        return false;
    }

    /**
     * 处理签名验证失败
     */
    private boolean handleInvalidSign(HttpServletResponse response, String language) throws IOException {
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        response.setContentType(CommonConstantEnum.CONTENT_TYPE_JSON.getValue());

        Map<String, Object> result = new HashMap<>();
        result.put(ResponseFieldEnum.CODE.getValue(), HttpServletResponse.SC_BAD_REQUEST);
        result.put(ResponseFieldEnum.MESSAGE.getValue(), getLocalizedMessage(language, ErrorMessageEnum.INVALID_SIGN));
        result.put(ResponseFieldEnum.SUCCESS.getValue(), false);
        result.put(ResponseFieldEnum.DATA.getValue(), null);

        response.getWriter().write(JSON.toJSONString(result));
        return false;
    }

    /**
     * 检查并锁定请求（防抖）
     * 使用 Redis SETNX 实现分布式锁，防止同一用户对同一接口的重复请求
     * 
     * @param userId 用户ID
     * @param requestURI 请求URI
     * @param request HttpServletRequest，用于存储锁的key，以便在afterCompletion中释放
     * @return true 如果成功获取锁（可以继续处理请求），false 如果已有正在处理的请求
     */
    private boolean checkAndLockRequest(String userId, String requestURI, HttpServletRequest request) {
        try {
            String client = request.getHeader("platform");
            // 生成防抖key：request_debounce:client:uid:requestURI
            String debounceKey = requestDebouncePrefix + client + userId + CommonConstantEnum.REDIS_KEY_SEPARATOR.getValue() + requestURI;
            
            // 使用 SETNX 尝试获取锁（如果key不存在则设置，存在则返回false）
            // SET key value NX EX seconds
            Boolean lockAcquired = stringRedisTemplate.opsForValue().setIfAbsent(
                    debounceKey, 
                    "1", 
                    debounceLockExpireSeconds, 
                    TimeUnit.SECONDS
            );

            if (Boolean.TRUE.equals(lockAcquired)) {
                // 成功获取锁，将key存储到请求属性中，以便在afterCompletion中释放
                request.setAttribute("debounceKey", debounceKey);
                log.debug("请求防抖：成功获取锁，uid={}, uri={}, key={}", userId, requestURI, debounceKey);
                return true;
            } else {
                // 锁已被占用，说明有正在处理的请求
                log.warn("请求防抖：检测到重复请求，uid={}, uri={}, key={}", userId, requestURI, debounceKey);
                return false;
            }
        } catch (Exception e) {
            log.error("请求防抖：检查锁失败，uid={}, uri={}", userId, requestURI, e);
            // 发生异常时，为了不影响正常请求，返回true允许继续处理
            return true;
        }
    }

    /**
     * 释放请求锁（防抖）
     * 在请求处理完成后释放锁
     * 
     * @param request HttpServletRequest
     */
    private void releaseRequestLock(HttpServletRequest request) {
        try {
            String debounceKey = (String) request.getAttribute("debounceKey");
            if (StringUtils.hasText(debounceKey)) {
                stringRedisTemplate.delete(debounceKey);
                log.debug("请求防抖：释放锁，key={}", debounceKey);
            }
        } catch (Exception e) {
            log.error("请求防抖：释放锁失败", e);
        }
    }

    /**
     * 处理重复请求
     * HTTP 429 Too Many Requests
     */
    private boolean handleDuplicateRequest(String language, HttpServletResponse response) throws IOException {
        // 使用数字常量 429，因为 SC_TOO_MANY_REQUESTS 在旧版本 Servlet API 中可能不存在
        int tooManyRequestsStatus = 429;
        response.setStatus(tooManyRequestsStatus);
        response.setContentType(CommonConstantEnum.CONTENT_TYPE_JSON.getValue());

        // 根据请求头中的语言获取多语言消息
        String message = getLocalizedMessage(language, ErrorMessageEnum.DUPLICATE_REQUEST);

        Map<String, Object> result = new HashMap<>();
        result.put(ResponseFieldEnum.CODE.getValue(), tooManyRequestsStatus);
        result.put(ResponseFieldEnum.MESSAGE.getValue(), message);
        result.put(ResponseFieldEnum.SUCCESS.getValue(), false);
        result.put(ResponseFieldEnum.DATA.getValue(), null);

        response.getWriter().write(JSON.toJSONString(result));
        return false;
    }

    /**
     * 根据请求头中的语言获取本地化消息
     * 
     * @param language 语言
     * @param errorMessage 错误消息枚举
     * @return 本地化后的消息
     */
    private String getLocalizedMessage(String language, ErrorMessageEnum errorMessage) {

        // 如果没有语言头，返回默认中文消息
        if (!StringUtils.hasText(language)) {
            return errorMessage.getValue();
        }

        // 转换为小写并去除空格
        language = language.trim().toLowerCase();

        // 根据错误类型和语言返回对应的消息
        switch (errorMessage) {
            case DUPLICATE_REQUEST:
                return getDuplicateRequestMessage(language);
            case UNAUTHORIZED:
                return getUnauthorizedMessage(language);
            case REQUEST_TIMEOUT:
                return getRequestTimeoutMessage(language);
            case INVALID_SIGN:
                return getInvalidSignMessage(language);
            default:
                return errorMessage.getValue();
        }
    }

    /**
     * 获取重复请求的多语言消息
     * 支持：zh（简体中文）、el（繁体中文）、en（英文）、th（泰语）
     */
    private String getDuplicateRequestMessage(String language) {
        // 支持的语言代码（支持 zh_CN, zh, en_US, en 等格式）
        if (language.startsWith("zh")) {
            // 简体中文
            return "重复请求，请稍后再试";
        } else if (language.startsWith("el")) {
            // 繁体中文（el 作为繁体中文标识）
            return "重複請求，請稍後再試";
        } else if (language.startsWith("en")) {
            // 英文
            return "Duplicate request, please try again later";
        } else if (language.startsWith("th")) {
            // 泰语
            return "คำขอซ้ำ กรุณาลองใหม่อีกครั้งในภายหลัง";
        } else {
            // 默认返回简体中文
            return "重复请求，请稍后再试";
        }
    }

    /**
     * 获取未授权的多语言消息
     * 支持：zh（简体中文）、el（繁体中文）、en（英文）、th（泰语）
     */
    private String getUnauthorizedMessage(String language) {
        if (language.startsWith("zh")) {
            // 简体中文
            return "未登录或登录已过期，请重新登录";
        } else if (language.startsWith("el")) {
            // 繁体中文
            return "未登錄或登錄已過期，請重新登錄";
        } else if (language.startsWith("en")) {
            // 英文
            return "Unauthorized or login expired, please login again";
        } else if (language.startsWith("th")) {
            // 泰语
            return "ไม่ได้รับอนุญาตหรือการเข้าสู่ระบบหมดอายุ กรุณาเข้าสู่ระบบอีกครั้ง";
        } else {
            // 默认返回简体中文
            return "未登录或登录已过期，请重新登录";
        }
    }

    /**
     * 获取请求超时的多语言消息
     * 支持：zh（简体中文）、el（繁体中文）、en（英文）、th（泰语）
     */
    private String getRequestTimeoutMessage(String language) {
        if (language.startsWith("zh")) {
            // 简体中文
            return "请求已超时，请重新发起请求";
        } else if (language.startsWith("el")) {
            // 繁体中文
            return "請求已超時，請重新發起請求";
        } else if (language.startsWith("en")) {
            // 英文
            return "Request timeout, please try again";
        } else if (language.startsWith("th")) {
            // 泰语
            return "คำขอหมดเวลา กรุณาลองใหม่อีกครั้ง";
        } else {
            // 默认返回简体中文
            return "请求已超时，请重新发起请求";
        }
    }

    /**
     * 获取签名验证失败的多语言消息
     * 支持：zh（简体中文）、el（繁体中文）、en（英文）、th（泰语）
     */
    private String getInvalidSignMessage(String language) {
        if (language.startsWith("zh")) {
            // 简体中文
            return "签名验证失败";
        } else if (language.startsWith("el")) {
            // 繁体中文
            return "簽名驗證失敗";
        } else if (language.startsWith("en")) {
            // 英文
            return "Signature verification failed";
        } else if (language.startsWith("th")) {
            // 泰语
            return "การตรวจสอบลายเซ็นล้มเหลว";
        } else {
            // 默认返回简体中文
            return "签名验证失败";
        }
    }

    /**
     * 请求处理完成后释放锁
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) throws Exception {
        // 释放请求防抖锁
        if (debounceEnabled) {
            releaseRequestLock(request);
        }
    }
}

