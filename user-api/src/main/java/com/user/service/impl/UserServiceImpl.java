package com.user.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.exchange.utils.RedisClient;
import com.user.entity.*;
import com.user.entity.dto.UnifiedSendReq;
import com.user.enums.*;
import com.user.feign.CmsUnifiedSendClient;
import com.user.mapper.*;
import com.user.req.UserLoginReq;
import com.user.req.UserReq;
import com.user.req.WithdrawAddrReq;
import com.user.resp.*;
import com.user.service.*;
import com.user.util.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.math.NumberUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 用户服务实现类
 */
@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    // CMS消息分类常量
    /** 账户与安全相关的业务 */
    private static final String CMS_CATEGORY_ACCOUNT_SECURITY = "2";
    
    // CMS触发条件常量
    /** 注册成功欢迎信 */
    private static final String CMS_TRIGGER_REGISTER_SUCCESS = "1";
    /** 登录/注册邮箱验证 */
    private static final String CMS_TRIGGER_EMAIL_VERIFY = "2";
    /** 二次验证(2FA)启用/关闭/重置 */
    private static final String CMS_TRIGGER_TWO_FACTOR_AUTHENTICATION = "3";
    
    // 登录类型常量
    /** 邮箱登录 */
    private static final int LOGIN_TYPE_EMAIL = 2;
    
    // 登录平台常量
    /** WEB平台 */
    private static final int LOGIN_PLATFORM_WEB = 1;
    /** H5平台 */
    private static final int LOGIN_PLATFORM_H5 = 2;
    /** APP平台 */
    private static final int LOGIN_PLATFORM_APP = 3;
    
    // 登录状态常量
    /** 登录成功 */
    private static final int LOGIN_STATUS_SUCCESS = 1;
    /** 登录失败 */
    private static final int LOGIN_STATUS_FAILED = 2;
    
    // 经纪人来源常量
    /** 受邀请 */
    private static final int AGENT_USER_SOURCE_INVITE = 1;
    /** 默认角色注册 */
    private static final int AGENT_USER_SOURCE_DEFAULT = 2;
    
    // 审核状态常量
    /** 失效 */
    private static final int AUDIT_STATUS_DISABLED = 0;
    /** 生效 */
    private static final int AUDIT_STATUS_ENABLED = 1;
    
    // AgentUser状态常量
    /** 无效 */
    private static final int AGENT_USER_STATUS_DISABLED = 0;
    /** 有效 */
    private static final int AGENT_USER_STATUS_ENABLED = 1;

    @Autowired
    private UserMapper userMapper;
    
    @Autowired
    private UserExtMapper userExtMapper;
    
    @Autowired
    private AgentUserMapper agentUserMapper;
    
    @Autowired
    private HistoryLoginMapper historyLoginMapper;
    
    @Autowired
    private HistorySettingMapper historySettingMapper;
    
    @Autowired
    private WithdrawAddrMapper withdrawAddrMapper;
    
    @Autowired
    private VerifyService verifyService;
    
    @Autowired
    private CmsUnifiedSendClient cmsUnifiedSendClient;
    
    @Autowired
    private HttpServletRequest request;
    
    
    @Autowired
    private ValidCodeApiService validCodeApiService;
    
    @Autowired
    private SendMessageService sendMessageService;
    
    @Autowired
    private HistoryLoginService historyLoginService;

    @Autowired
    private IReturnCodeLanguageService returnCodeLanguageService;

    /**
     * 登录第一步，账号密码验证
     * @param req
     * @return
     */
    @Override
    public Result<UserLoginResp> login(UserLoginReq req) {
        // 参数校验
        if (StringUtils.isBlank(req.getLoginPword()) || StringUtils.isBlank(req.getMobileNumber())) {
            return Result.fail(WebApiResultType.LoginDataCheck.code, WebApiResultType.LoginDataCheck.message);
        }
        
        // 用户信息查询
        User user = getUserByMobileNumber(req.getMobileNumber());
        // 检查用户是否存在
        if (user == null) {
            return Result.fail(WebApiResultType.UserDoesNotExist.code, WebApiResultType.UserDoesNotExist.message);
        }
        
        // 判断 key 是否存在于 Redis 中
        String loginFailedKey = RedisPrefix.USER_LOGIN_FAILED_KEY_PREFIX + user.getId();
        Boolean keyExists = RedisClient.existsKey(loginFailedKey);
        if (keyExists) {
            String loginNumStr = RedisClient.getString(loginFailedKey);
            if (StringUtils.isNotBlank(loginNumStr)) {
                int loginNum = Integer.parseInt(loginNumStr);
                if (loginNum >= Constants.MAX_FAILED_COUNT) {
                    String errorMsg = WebApiResultType.RepeatLoginError.message;
                    return Result.fail(WebApiResultType.RepeatLoginError.code, errorMsg);
                }
            }
        }
        
        // 检查用户是否注销
        if (Objects.equals(user.getStatus(), UserStatus.DELETED.getCode())) {
            return Result.fail(WebApiResultType.UserLoggedOut.code, WebApiResultType.UserLoggedOut.message);
        }
        
        // 用户登录冻结状态验证
        if (Objects.equals(user.getLoginStatus(), LoginStatus.LOCKED.getCode())) {
            return Result.fail(WebApiResultType.UserLocked.code, WebApiResultType.UserLocked.message);
        }

        // 通过本次IP与设备ID，用户ID查询，是否存在记录信息
        HistoryLogin historyLogin = historyLoginService.findByIPAndDeviceId(user.getId(), BaseService.getDeviceId(), BaseService.getClientRemoteIp());
        if (historyLogin == null) { // 当前设备ID与IP下，没有成功记录（判定新登录）
            // 消息发送
            try {
                // 参数准备
                Map<String, Object> paramMap = new HashMap<>();
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                // 获取系统时区并转换为对应时区的时间
                String timezone = BaseService.getTimeZone();
                LocalDateTime now = BaseService.getCurrentTimeInTimezone(timezone);
                paramMap.put(TemplateCodeEnum.CURRENT_TIME.getValue(), now.format(formatter));
                paramMap.put(TemplateCodeEnum.DEVICE.getValue(), BaseService.getDeviceId());
                paramMap.put(TemplateCodeEnum.IP.getValue(), BaseService.getClientRemoteIp());
                sendMessageService.sendMessageAsync(MessageTypeAndTriggerEnum.NEW_DEVICE.getTypeValue(),
                        MessageTypeAndTriggerEnum.NEW_DEVICE.getTriggerValue(),
                        paramMap, user.getId().toString(), user.getEmail(), BaseService.getLangKey());
            } catch (Exception e) {
                log.error("发送消息失败", e);
            }
        }

        // 密码验证
        boolean isPasswordValid = checkPassword(user, req.getLoginPword());
        if (!isPasswordValid) {
            Long failedCount = 0L;
            // 密码错误，记录登录失败次数
            if (keyExists) {
                // 次数加1
                failedCount = RedisClient.incrKey(loginFailedKey);
            } else {
                // 存入Redis，初始值1（存储为字符串）
                RedisClient.setAndExpire(loginFailedKey, "1", 2L, TimeUnit.HOURS);
                failedCount = 1L;
            }
            String errorMsg = "";
            String code = WebApiResultType.LoginError.code;
            if (failedCount == 1L || failedCount == 2L) {
                errorMsg = WebApiResultType.LoginError.message;
            } else if (failedCount < Constants.MAX_FAILED_COUNT) {
                // 获取错误消息，如果包含%s，则替换为剩余次数
                int remainingChances = Math.toIntExact(Constants.MAX_FAILED_COUNT - failedCount);
                errorMsg = String.format(WebApiResultType.LoginErrorNumber.message, remainingChances);
                code = WebApiResultType.LoginErrorNumber.code;
            } else {
                errorMsg = WebApiResultType.RepeatLoginError.message;
                code = WebApiResultType.RepeatLoginError.code;
                // 冻结-消息发送
                try {
                    // 参数准备
                    Map<String, Object> paramMap = new HashMap<>();
                    paramMap.put(TemplateCodeEnum.REASON.getValue(), WebApiResultType.PASSWORD_ERROR_FIVE.message);
                    sendMessageService.sendMessageAsync(MessageTypeAndTriggerEnum.ACCOUNT_LOCK.getTypeValue(),
                            MessageTypeAndTriggerEnum.ACCOUNT_LOCK.getTriggerValue(),
                            paramMap, user.getId().toString(), user.getEmail(), BaseService.getLangKey());
                } catch (Exception e) {
                    log.error("发送消息失败", e);
                }
                // 检查该用户所有设备登录情况
                Map<Object, Object> map = RedisClient.hmget(RedisPrefix.USER_TOKEN_LIST + user.getId());
                if (map != null && !map.isEmpty()) {
                    map.forEach((k, v) -> {
                        String token = (String) v;
                        RedisClient.deleteKey(RedisPrefix.TOKEN_USER + token);
                    });
                    log.info("登录失败次数达到5次，删除token_list,用户ID:{}", user.getId());
                    RedisClient.deleteKey(RedisPrefix.USER_TOKEN_LIST + user.getId());
                }
            }
            // 生成登录记录
            historyLoginService.addHistoryLogin(user, req.getMobileNumber(), 2, WebApiResultType.PwdError.message);
            return Result.fail(code, errorMsg);
        } else {
            // 登录成功，清空登录失败次数
            UserLoginResp resp = new UserLoginResp();
            resp.setId(user.getId());
            resp.setEmail(user.getEmail());
            resp.setNickname(user.getNickname());
            resp.setGoogleAuthenticatorStatus(user.getGoogleAuthenticatorStatus());
            
            // 登录类型
            String checkType = getCheckType(user, req.getMobileNumber());
            resp.setCheckType(checkType);
            
            // 生成token
            String token = createToken(user.getId());
            resp.setToken(token);
            
            // 将token存入redis
            String userTokenKey = RedisPrefix.TOKEN_TEST + token;
            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(user), 2L, TimeUnit.HOURS);
            
            // redis删除登录失败次数
            RedisClient.deleteKey(loginFailedKey);
            
            // 生成登录记录
            historyLoginService.addHistoryLogin(user, req.getMobileNumber(), 1, null);
            
            return Result.success(resp);
        }
    }

    @Override
    public Result<UserLoginResp> confirmLogin(UserLoginReq req) {
        if (StringUtils.isBlank(req.getToken()) || StringUtils.isBlank(req.getCheckType())) {
            return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
        }
        
        // 从Redis获取用户信息
        String userTestTokenKey = RedisPrefix.TOKEN_TEST + req.getToken();
        String userJson = RedisClient.getString(userTestTokenKey);
        if (StringUtils.isBlank(userJson)) {
            return Result.fail(WebApiResultType.TokenInvalid.code, WebApiResultType.TokenInvalid.message);
        }
        
        User user = JSON.parseObject(userJson, User.class);
        String checkType = req.getCheckType();
        String authCode = StringUtils.isNotBlank(req.getEmailAuthCode()) ? req.getEmailAuthCode() : req.getGoogleCode();
        
        if (StringUtils.isBlank(authCode)) {
            return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
        }
        
        // 检查CMS模块验证标记，如果存在，则直接通过验证
        // 前端会调用CMS的验证接口，验证成功后会在Redis中存储验证通过的key
        boolean cmsResult = BaseService.cmsCheck(VerifySceneType.REGISTER_AND_LOGIN.getCode(), user.getId(), user.getEmail());
        if (!cmsResult) {
            // 如果CMS验证未通过，返回错误
            return Result.fail(WebApiResultType.ValidateCodeError.code, WebApiResultType.ValidateCodeError.message);
        }
        
        // 登录成功，生成正式token
        String token = BaseService.createToken(user.getId());
        String source = BaseService.getClientType();
        
        // 保存用户信息到正式Token
        String userTokenKey = RedisPrefix.TOKEN_USER + token;
        if (ClientType.APP.getCode().equals(source)) {
            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(user), Constants.APP_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
        } else if (ClientType.WEB.getCode().equals(source)) {
            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(user), Constants.WEB_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
        } else {
            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(user), Constants.TOKEN_TTL, TimeUnit.SECONDS);
        }
        
        // 删除临时TOKEN
        RedisClient.deleteKey(userTestTokenKey);
        
        // 检查是否多端登录
        String oldToken = RedisClient.hgetString(RedisPrefix.USER_TOKEN_LIST + user.getId(), source);
        if (StringUtils.isNotBlank(oldToken)) {
            // 删除旧token
            RedisClient.deleteKey(RedisPrefix.TOKEN_USER + oldToken);
        }
        // 更新token列表
        RedisClient.hset(RedisPrefix.USER_TOKEN_LIST + user.getId(), source, token);
        
        // 更新用户信息
        this.updateById(user);
        
        UserLoginResp resp = new UserLoginResp();
        resp.setToken(token);
        resp.setId(user.getId());
        resp.setEmail(user.getEmail());
        resp.setNickname(user.getNickname());
        
        return Result.success(resp);
    }

    /**
     * 第一步：用户注册 - 校验注册基础参数
     * 只校验邮箱格式和是否已注册，返回token用于后续步骤
     */
    @Override
    public Result<UserLoginResp> register(UserLoginReq req) {
        // 1. 参数校验
        String email = req.getEmail() == null ? "" : req.getEmail();
        if (StringUtils.isBlank(email)) {
            return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
        }
        
        // 2. 验证邮箱格式
        if (!BaseService.emailCheck(email)) {
            return Result.fail(WebApiResultType.EmailFormatError.code, WebApiResultType.EmailFormatError.message);
        }
        
        // 3. 检查邮箱是否已注册
        User existUser = userMapper.getUserByEmail(email);
        if (existUser != null) {
            if (existUser.getStatus() != null && existUser.getStatus().equals(UserStatus.DELETED.getCode())) {
                return Result.fail(WebApiResultType.UserLoggedOut.code, WebApiResultType.UserLoggedOut.message);
            }
            // 邮箱已注册
            return Result.fail(WebApiResultType.RegisteredEmail.code, WebApiResultType.RegisteredEmail.message);
        }
        
        try {
            // 4. 生成注册token并返回
            String redis_key = RedisPrefix.REGISTER_KEY + email;
            String token = BaseService.createTempToken(redis_key);
            
            // 存入Redis,过期5分钟
            RedisClient.setAndExpire(redis_key, token, 300L, TimeUnit.SECONDS);
            
            UserLoginResp userLoginResp = new UserLoginResp();
            userLoginResp.setToken(token);
            userLoginResp.setRegisterCode(email); // 设置registerCode用于后续步骤
            
            return Result.success(userLoginResp);
        } catch (org.springframework.data.redis.RedisConnectionFailureException e) {
            log.error("register Redis connection failed: {}", e.getMessage(), e);
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        } catch (Exception e) {
            log.error("register exception = {}", e.getMessage(), e);
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        }
    }

    @Override
    public Result<String> logout() {
        // 从请求头获取token
        String token = BaseService.getToken();
        if (StringUtils.isBlank(token)) {
            return Result.success("登出成功");
        }
        
        // 获取当前用户
        User user = BaseService.getUser();
        if (user == null) {
            return Result.success("登出成功");
        }
        
        // 删除TOKEN
        RedisClient.deleteKey(RedisPrefix.TOKEN_USER + token);
        
        // 删除token列表中的token
        String source = BaseService.getClientType();
        if (StringUtils.isNotBlank(source)) {
            boolean hashKeyExists = RedisClient.hexists(RedisPrefix.USER_TOKEN_LIST + user.getId(), source);
            if (hashKeyExists) {
                RedisClient.hdel(RedisPrefix.USER_TOKEN_LIST + user.getId(), source);
            }
        }
        
        // 没有其它TOKEN时，删除TOKEN列表
        Map<Object, Object> map = RedisClient.hmget(RedisPrefix.USER_TOKEN_LIST + user.getId());
        if (map == null || map.isEmpty()) {
            RedisClient.deleteKey(RedisPrefix.USER_TOKEN_LIST + user.getId());
        }
        
        return Result.success("登出成功");
    }

    @Override
    public Result<UserInfoResp> getUserInfo() {
        // 从请求头获取token，获取当前登录用户
        User user = BaseService.getUser();
        if (user == null) {
            return Result.fail(WebApiResultType.NotLogin.code, WebApiResultType.NotLogin.message);
        }
        
        UserExt userExt = userExtMapper.getByUid(user.getId());
        UserInfoResp resp = new UserInfoResp();
        resp.setId(user.getId());
        resp.setEmail(user.getEmail());
        resp.setNickname(user.getNickname());
        resp.setSignatureInfo(user.getSignatureInfo());
        resp.setPictureUrl(user.getPictureUrl());
        if (userExt != null) {
            resp.setLangKey(userExt.getLangKey());
            resp.setNotifyTypes(userExt.getNotifyTypes());
        }
        
        // 获取提币地址列表
        List<WithdrawAddr> addrs = withdrawAddrMapper.findByUid(user.getId().longValue());
        if (addrs != null) {
            resp.setWithdrawAddrs(addrs.stream().map(addr -> {
                WithdrawAddrResp addrResp = new WithdrawAddrResp();
                addrResp.setId(addr.getId());
                addrResp.setCoinSymbol(addr.getCoinSymbol());
                addrResp.setMainnet(addr.getMainnet());
                addrResp.setCoinType(addr.getCoinType());
                addrResp.setAddress(addr.getAddress());
                addrResp.setName(addr.getName());
                return addrResp;
            }).collect(Collectors.toList()));
        } else {
            resp.setWithdrawAddrs(new ArrayList<>());
        }
        
        return Result.success(resp);
    }

    @Override
    public Result<String> updatePicture(UserReq req) {
        User user = BaseService.getUser();
        if (user == null) {
            return Result.fail(WebApiResultType.NotLogin.code, WebApiResultType.NotLogin.message);
        }
        String pictureUrl = req.getPictureUrl();
        // 校验参数
        if (StringUtils.isBlank(pictureUrl)) {
            return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
        }

        user.setId(user.getId());
        user.setPictureUrl(pictureUrl);
        user.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        boolean result = this.updateById(user);
        if (!result) {
            return Result.fail(WebApiResultType.UpdateError.code, WebApiResultType.UpdateError.message);
        }
        // 更新用户信息到缓存(多端)
        String hashKey = RedisPrefix.USER_TOKEN_LIST + user.getId();
        Map<Object, Object> userMap = RedisClient.hmget(hashKey);
        if (userMap != null) {
            userMap.forEach((key, value) -> {
                String token = (String) value;
                String source = (String) key;
                String userTokenKey = RedisPrefix.TOKEN_USER + token;
                if (ClientType.APP.getCode().equals(source)) {
                    RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(user), Constants.APP_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                } else if (ClientType.WEB.getCode().equals(source)) {
                    RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(user), Constants.WEB_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                } else {
                    RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(user), Constants.TOKEN_TTL, TimeUnit.SECONDS);
                }
            });
        }
        return Result.success(WebApiResultType.Success.message);
    }

    @Override
    public Result<String> updateNickname(UserReq req) {
        User user = BaseService.getUser();
        if (user == null) {
            return Result.fail(WebApiResultType.NotLogin.code, WebApiResultType.NotLogin.message);
        }
        String nickname = req.getNickname();
        // 校验参数
        if (StringUtils.isEmpty(nickname)) {
            return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
        }
        // 验证昵称是否唯一（排除当前用户）
        if (!isNicknameUnique(nickname, user.getId())) {
            return Result.fail(WebApiResultType.USER_NICKNAME_EXISTS.code, WebApiResultType.USER_NICKNAME_EXISTS.message);
        }
        user.setId(user.getId());
        user.setNickname(nickname);
        user.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        boolean result = this.updateById(user);
        if (!result) {
            return Result.fail(WebApiResultType.UpdateError.code, WebApiResultType.UpdateError.message);
        }

        // 重新从数据库获取最新用户信息，确保数据完整
        user = this.getById(user.getId());

        // 创建 final 变量供 lambda 使用
        final User finalUser = user;

        // 更新用户信息到缓存(多端)
        String hashKey = RedisPrefix.USER_TOKEN_LIST + user.getId();
        Map<Object, Object> userMap = RedisClient.hmget(hashKey);
        if (userMap != null) {
            userMap.forEach((key, value) -> {
                String token = (String) value;
                String source = (String) key;
                String userTokenKey = RedisPrefix.TOKEN_USER + token;
                if (ClientType.APP.getCode().equals(source)) {
                    RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.APP_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                } else if (ClientType.WEB.getCode().equals(source)) {
                    RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.WEB_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                } else {
                    RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.TOKEN_TTL, TimeUnit.SECONDS);
                }
            });
        }

        // 更新当前请求的 attribute，使当前请求能立即看到最新数据
        if (request != null) {
            request.setAttribute("user", JSON.toJSONString(user));
        }

        return Result.success(WebApiResultType.Success.message);
    }

    @Override
    public Result<String> updateSignature(UserReq req) {
        User user = BaseService.getUser();
        if (user == null) {
            return Result.fail(WebApiResultType.NotLogin.code, WebApiResultType.NotLogin.message);
        }
        String signatureData = req.getSignatureData();
        // 校验参数
        if (StringUtils.isEmpty(signatureData)) {
            return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
        }
        user.setId(user.getId());
        user.setSignatureInfo(signatureData);
        user.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        boolean result = this.updateById(user);
        if (!result) {
            return Result.fail(WebApiResultType.UpdateError.code, WebApiResultType.UpdateError.message);
        }

        // 重新从数据库获取最新用户信息，确保数据完整
        user = this.getById(user.getId());

        // 创建 final 变量供 lambda 使用
        final User finalUser = user;

        // 更新用户信息到缓存(多端)
        String hashKey = RedisPrefix.USER_TOKEN_LIST + user.getId();
        Map<Object, Object> userMap = RedisClient.hmget(hashKey);
        if (userMap != null) {
            userMap.forEach((key, value) -> {
                String token = (String) value;
                String source = (String) key;
                String userTokenKey = RedisPrefix.TOKEN_USER + token;
                if (ClientType.APP.getCode().equals(source)) {
                    RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.APP_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                } else if (ClientType.WEB.getCode().equals(source)) {
                    RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.WEB_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                } else {
                    RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.TOKEN_TTL, TimeUnit.SECONDS);
                }
            });
        }

        // 更新当前请求的 attribute，使当前请求能立即看到最新数据
        if (request != null) {
            request.setAttribute("user", JSON.toJSONString(user));
        }

        return Result.success(WebApiResultType.Success.message);
    }

    @Override
    public Result<String> updateLangKey(UserReq req) {
        User user = BaseService.getUser();
        if (user == null) {
            return Result.fail(WebApiResultType.NotLogin.code, WebApiResultType.NotLogin.message);
        }
        String lang = req.getLang();
        // 如果 lang 为空，尝试从 langKey 获取
        if (StringUtils.isEmpty(lang)) {
            lang = req.getLangKey();
        }
        // 校验参数
        if (StringUtils.isEmpty(lang)) {
            return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
        }
        UserExt userExt = userExtMapper.getByUid(user.getId());
        if (userExt == null) {
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        }
        userExt.setLangKey(lang);
        userExt.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        int result = userExtMapper.updateById(userExt);
        if (result <= 0) {
            return Result.fail(WebApiResultType.UpdateError.code, WebApiResultType.UpdateError.message);
        }
        // 存放缓存
        String key = String.format(Constants.USER_LANG_KEY, userExt.getUid());
        RedisClient.set(key, lang);
        return Result.success(WebApiResultType.Success.message);
    }

    @Override
    public Result<String> updateNotifyTypes(UserReq req) {
        User user = BaseService.getUser();
        if (user == null) {
            return Result.fail(WebApiResultType.NotLogin.code, WebApiResultType.NotLogin.message);
        }
        String notifyTypes = req.getNotifyTypes();
        // 校验参数
        if (StringUtils.isEmpty(notifyTypes)) {
            return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
        }
        UserExt userExt = userExtMapper.getByUid(user.getId());
        if (userExt == null) {
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        }
        userExt.setNotifyTypes(notifyTypes);
        userExt.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        int result = userExtMapper.updateById(userExt);
        if (result <= 0) {
            return Result.fail(WebApiResultType.UpdateError.code, WebApiResultType.UpdateError.message);
        }
        // 存放缓存
        String key = String.format(Constants.USER_NOTIFY_TYPES_KEY, userExt.getUid());
        RedisClient.set(key, notifyTypes);
        return Result.success(WebApiResultType.Success.message);
    }

    /**
     * 开启Google认证
     * Open the Google Authentication
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<String> googleVerify(UserLoginReq req) {
        try {
            // 校验用户是否登录
            User user = BaseService.getUser();
            if (user == null) {
                return Result.fail(WebApiResultType.NotLogin.code, WebApiResultType.NotLogin.message);
            }
            
            // 校验参数
            // 密码改为可选，兼容新版本不传密码的情况
            if (StringUtils.isBlank(req.getGoogleKey()) || StringUtils.isBlank(req.getGoogleCode())) {
                return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
            }
            
            // 接收参数
            String loginPwd = req.getLoginPwd();
            String googleKey = req.getGoogleKey();
            String googleCode = req.getGoogleCode();
            
            // 只有当前端传递了密码时，才进行密码校验
            boolean needPasswordCheck = StringUtils.isNotEmpty(loginPwd);
            if (needPasswordCheck && !checkPassword(user, loginPwd)) {
                return Result.fail(WebApiResultType.PwdError.code, WebApiResultType.PwdError.message);
            }

            boolean isOk = false;
            // 检查CMS模块验证标记，如查存在，则直接通过验证
            // 不存在，通过原来方式验证
            boolean cmsResult = BaseService.cmsCheck(VerifySceneType.GOOGLE_BIND.getCode(),user.getId(),user.getEmail());
            if (cmsResult) {
                isOk = true;
            }else{
                // 谷歌验证码校验
                if (!NumberUtils.isNumber(googleCode)) {
                    return Result.fail(WebApiResultType.GoogleCodeError.code, WebApiResultType.GoogleCodeError.message);
                } else {
                    GoogleAuthenticator authenticator = new GoogleAuthenticator();
                    isOk = authenticator.check_code(googleKey, Long.parseLong(googleCode), System.currentTimeMillis());
                    log.info("googleVerify isOK = {}", isOk);
                }
            }

            if (isOk) {
                // 验证通过，保存到数据库
                user.setGoogleAuthenticatorStatus(GoogleAuthStatus.ENABLED.getCode());
                user.setGoogleAuthenticatorKey(googleKey);
                user.setMtime(LocalDateTime.now(ZoneOffset.UTC));
                int result = userMapper.updateById(user);
                if (result < 1) {
                    return Result.fail(WebApiResultType.OperateFail.code, WebApiResultType.OperateFail.message);
                }
                
                // 重新从数据库获取最新用户信息
                user = this.getById(user.getId());
                final User finalUser = user;
                
                // 更新用户信息到缓存(多端)
                String hashKey = RedisPrefix.USER_TOKEN_LIST + user.getId();
                Map<Object, Object> userMap = RedisClient.hmget(hashKey);
                if (userMap != null) {
                    userMap.forEach((key, value) -> {
                        String token = (String) value;
                        String source = (String) key;
                        String userTokenKey = RedisPrefix.TOKEN_USER + token;
                        if (ClientType.APP.getCode().equals(source)) {
                            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.APP_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                        } else if (ClientType.WEB.getCode().equals(source)) {
                            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.WEB_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                        } else {
                            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.TOKEN_TTL, TimeUnit.SECONDS);
                        }
                    });
                }
                
                // 更新当前请求的 attribute
                if (request != null) {
                    request.setAttribute("user", JSON.toJSONString(finalUser));
                }
                
                // 消息发送
                try {
                    // 参数准备
                    Map<String, Object> paramMap = new HashMap<>();
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                    // 获取当前时间（UTC时区）
                    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
                    paramMap.put(TemplateCodeEnum.CURRENT_TIME.getValue(), now.format(formatter));
                    paramMap.put(TemplateCodeEnum.OPERATION_TYPE.getValue(), WebApiResultType.BIND_GOOGLE.message);
                    
                    // 使用sendMessageService异步发送
                    sendMessageService.sendMessageAsync(MessageTypeAndTriggerEnum.TWO_FACTOR_AUTHENTICATION.getTypeValue(),
                            MessageTypeAndTriggerEnum.TWO_FACTOR_AUTHENTICATION.getTriggerValue(),
                            paramMap, user.getId().toString(), user.getEmail(), BaseService.getLangKey());
                } catch (Exception e) {
                    log.error("发送消息失败", e);
                }
                
                return Result.success(WebApiResultType.Success.message);
            } else {
                return Result.fail(WebApiResultType.GoogleCodeError.code, WebApiResultType.GoogleCodeError.message);
            }
        } catch (Exception e) {
            log.error("googleVerify exception = {}", e);
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        }
    }

    @Override
    public Result<InviteResp> getInviteInfo() {
        // TODO: 获取当前用户的邀请信息
        InviteResp resp = new InviteResp();
        // resp.setInviteCode(inviteCode);
        // resp.setInviteUrl(inviteUrl);
        // resp.setInviteQrCode(qrCode);
        return Result.success(resp);
    }

    @Override
    public Result<String> addWithdrawAddr(WithdrawAddrReq req) {
        // TODO: 实现添加提币地址逻辑
        // 1. 验证邮箱验证码和谷歌验证码
        // 2. 添加提币地址
        return Result.success("添加成功");
    }

    @Override
    public Result<String> deleteWithdrawAddr(Long id) {
        // TODO: 实现删除提币地址逻辑
        return Result.success("删除成功");
    }

    @Override
    public Result<List<WithdrawAddrResp>> getWithdrawAddrList() {
        // TODO: 获取提币地址列表
        return Result.success(new ArrayList<>());
    }

    /**
     * 创建用户扩展信息
     */
    private void createUserExt(User user, String invitedCode) {
        // 从请求头获取语言
        String langKey = BaseService.getLangKey();
        
        UserExt ext = new UserExt();
        ext.setUid(user.getId());
        ext.setInviteCode(createInviteCode(String.valueOf(user.getId())));
        ext.setInvitedCode(StringUtils.isNotBlank(invitedCode) ? invitedCode : "");
        // 使用平台币作为交易手续费的开关：0使用，1停用（默认使用）
        int useFeeCoinOpen = 0;
        ext.setUseFeeCoinOpen(useFeeCoinOpen);
        ext.setFeeCoinRate(java.math.BigDecimal.ZERO);
        ext.setLanguage(langKey);
        // 通知消息设置：默认开启所有通知类型（1,2,3）
        String defaultNotifyTypes = "1,2,3";
        ext.setNotifyTypes(defaultNotifyTypes);
        // 涨跌色：1=绿涨|跌红，2=红涨|绿跌（默认绿涨红跌）
        int riseFallColor = 1;
        ext.setRiseFallColor(riseFallColor);
        ext.setLangKey(langKey);
        ext.setCtime(LocalDateTime.now(ZoneOffset.UTC));
        ext.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        userExtMapper.insert(ext);
    }

    /**
     * 生成邀请码
     */
    private String createInviteCode(String uid) {
        char[] letters = {'A', 'E', 'Q', 'W', 'Z', 'T', 'V', 'L', 'H', 'G'};
        StringBuilder invite = new StringBuilder();
        if (StringUtils.isNotBlank(uid)) {
            for (int i = 0; i < uid.length(); i++) {
                int digit = Character.getNumericValue(uid.charAt(i));
                if (digit >= 0 && digit < letters.length) {
                    invite.append(letters[digit]);
                }
            }
        }
        return invite.toString();
    }

    /**
     * 创建邀请链路（完全按照spot-api实现）
     */
    @Transactional(rollbackFor = Exception.class)
    public void createAgentUser(String invitedCode, Integer uid) {
        try {
            int pid = 0;
            int level = 0;
            int roleId = 0;
            String uidPath;
            String roleName = "";

            // 先检查是否通过share_link表找到邀请人（如果有ShareLinkMapper）
            Long partnerUid = null;
            AgentUser parentUser = null;

            // 如果user-api中有ShareLinkMapper，可以查询partner数据库
            // try {
            //     partnerUid = shareLinkMapper.selectUidByInviteCode(invitedCode);
            //     if (partnerUid != null && partnerUid > 0) {
            //         parentUser = agentUserMapper.findUserByUid(partnerUid);
            //         if (parentUser != null) {
            //             log.info("通过partner数据库share_link表找到邀请人 invitedCode={}, uid={}", invitedCode, partnerUid);
            //         }
            //     }
            // } catch (Exception e) {
            //     log.warn("查询partner数据库share_link表失败, inviteCode={}, error={}", invitedCode, e.getMessage());
            // }

            if (parentUser == null) {
                parentUser = getParentAgent(invitedCode);
            }
            if (parentUser == null) {
                uidPath = "[" + uid + "]";
            } else {
                pid = parentUser.getUid();
                level = parentUser.getLevel() + 1;
                uidPath = parentUser.getUidPath() + ",[" + uid + "]";
            }
            initInviteAgentUser(uid, pid, roleId, level, roleName, invitedCode, uidPath);
            log.info("======初始化一个受邀请用户结束");

            // 异步发送share_link邀请注册RocketMQ消息（可选，暂时注释）
            // final int finalPid = pid;
            // CompletableFuture.runAsync(() -> {
            //     try {
            //         Thread.sleep(5000);
            //         sendShareLinkInviteMessage(uid, invitedCode, finalPid);
            //         log.info("======送share_link邀请注册RocketMQ消息");
            //     } catch (Exception e) {
            //         log.error("异步发送share_link邀请注册RocketMQ消息失败, uid={}, invitedCode={}, pid={}, error={}",
            //                 uid, invitedCode, finalPid, e.getMessage(), e);
            //     }
            // });

        } catch (Exception e) {
            log.info("创建经纪人失败 invitedCode={},uid={},e={}", invitedCode, uid, e);
        }
    }

    /**
     * 获取父级经纪人信息
     */
    private AgentUser getParentAgent(String invitedCode) {
        if (StringUtils.isBlank(invitedCode)) {
            return null;
        }
        // 查询 user_ext 表获取邀请人信息
        UserExt parentExt = null;
        LambdaQueryWrapper<UserExt> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserExt::getInviteCode, invitedCode);
        queryWrapper.last("limit 1");
        List<UserExt> userExtList = userExtMapper.selectList(queryWrapper);
        if (userExtList.size() > 0) {
            parentExt = userExtList.get(0);
        }
        if (parentExt == null || parentExt.getUid() == null) {
            log.info("001父级扩展为空={}", parentExt);
            return null;
        }
        AgentUser parentAgentUser = agentUserMapper.findUserByUid(Long.valueOf(parentExt.getUid()));
        if (parentAgentUser == null) {
            log.info("002父级经纪人为空invitedCode={}", invitedCode);
            return null;
        }
        return parentAgentUser;
    }

    /**
     * 初始化一个受邀请用户
     *
     * @param uid         uid
     * @param pid         父级uid
     * @param rid         角色id
     * @param level       等级
     * @param roleName    角色名称
     * @param invitedCode 邀请码
     * @param uidPath     等级路径
     */
    public void initInviteAgentUser(int uid, int pid, int rid, int level, String roleName, String invitedCode, String uidPath) {
        AgentUser agentUser = new AgentUser();
        agentUser.setUid(uid);
        agentUser.setPid(pid);
        agentUser.setInviteCode(invitedCode);
        // 审核状态：0:失效, 1:生效
        agentUser.setAuditStatus(AUDIT_STATUS_DISABLED);
        agentUser.setCtime(LocalDateTime.now(ZoneOffset.UTC));
        agentUser.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        agentUser.setAuditTime(LocalDateTime.now(ZoneOffset.UTC));
        agentUser.setTakeDate(LocalDate.now(ZoneOffset.UTC));
        
        // 经纪人来源：0.平台授权 1.受邀请 2.默认角色注册
        int source = AGENT_USER_SOURCE_INVITE;
        if (pid == 0) {
            source = AGENT_USER_SOURCE_DEFAULT;
        }
        agentUser.setType(source);
        agentUser.setRoleId(rid);
        agentUser.setRoleName(roleName);
        agentUser.setChildRoleId(rid);
        agentUser.setChildRoleName(roleName);
        agentUser.setLevel(level);
        agentUser.setUidPath(uidPath);
        // 用户状态：0.无效 1.有效
        int status = rid > 0 ? AGENT_USER_STATUS_ENABLED : AGENT_USER_STATUS_DISABLED;
        agentUser.setStatus(status);
        
        agentUserMapper.insert(agentUser);
    }

    /**
     * 验证密码
     */
    private boolean checkPassword(User user, String inputPassword) {
        if (user == null || StringUtils.isBlank(inputPassword) || StringUtils.isBlank(user.getLoginPword())) {
            return false;
        }
        Integer uid = user.getId();
        String loginPword = user.getLoginPword();
        // MD5加密
        String hashPwd = MD5Util.getMD5( uid.toString() + inputPassword);
        return hashPwd.equals(loginPword);
    }

    /**
     * 加密用户密码
     */
    private String encryptUserPassword(String inputPassword, Integer uid) {
        // MD5加密
        return MD5Util.getMD5(uid.toString() + inputPassword);
    }
    
    /**
     * 通过邮箱或手机号查询用户是否存在
     * @param username 邮箱或手机号
     * @return  返回用户是否存在
     */
    private User getUserByMobileNumber(String username) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        List<User> userList = new ArrayList<>();
        if (username.contains(Constants.EMAIL_SPECIAL)) { //邮箱登录
            wrapper.eq(User::getEmail, username);
            userList = this.list(wrapper);
        } else {
            wrapper.eq(User::getMobileNumber, username);
            userList = this.list(wrapper);
            // 如果没找到，尝试通过国家码+手机号查询（如果有这个方法）
            // if (userList == null || userList.isEmpty()) {
            //     userList = userMapper.selectByCountryCodeAndMobileNumber("+" + username);
            // }
        }
        if (userList == null || userList.isEmpty()) {
            return null;
        } else {
            return userList.get(0);
        }
    }
    
    /**
     * 用户登录方式
     * @param user 用户
     * @param userName 登录信息
     * @return 返回
     */
    private String getCheckType(User user, String userName) {
        if (Objects.equals(user.getGoogleAuthenticatorStatus(), UserLoginCheckType.GOOGLE.getCode())) {
            return UserLoginCheckType.GOOGLE.getCode().toString();
        } else if (!userName.contains(Constants.EMAIL_SPECIAL)) {
            return UserLoginCheckType.PHONE.getCode().toString();
        } else {
            return UserLoginCheckType.EMAIL.getCode().toString();
        }
    }
    
    /**
     * 用户所有登录方式
     * @param user 用户信息
     * @return 返回
     */
    private Map<String, String> fillUserBindInfo(User user) {
        Map<String, String> typeList = new HashMap<>();
        Integer googleAuthenticatorStatus = user.getGoogleAuthenticatorStatus();
        if (googleAuthenticatorStatus != null && googleAuthenticatorStatus == 1) {
            typeList.put(UserLoginCheckType.GOOGLE.getCode().toString(), UserLoginCheckType.GOOGLE.getValue());
        }
        if (StringUtils.isNotBlank(user.getEmail())) {
            typeList.put(UserLoginCheckType.EMAIL.getCode().toString(), UserLoginCheckType.EMAIL.getValue());
        }
        Integer mobileAuthenticatorStatus = user.getMobileAuthenticatorStatus();
        if (mobileAuthenticatorStatus != null && mobileAuthenticatorStatus == 1) {
            typeList.put(UserLoginCheckType.PHONE.getCode().toString(), UserLoginCheckType.PHONE.getValue());
        }
        return typeList;
    }
    
    /**
     * 创建用户唯一token
     * Create user only token
     * @param uid 用户ID
     * @return 返回
     */
    protected String createToken(Integer uid) {
        if (uid == null) {
            uid = 1;
        }
        return MD5Util.getMD5(uid.toString() + System.currentTimeMillis() + Constants.API_TOKEN_SALT) 
                + UUID.randomUUID().toString().replaceAll("-", "");
    }

    /**
     * 第二步：获取邮箱验证码（新版本，调用cms）
     * 公共方法，支持注册、登录、找回密码、开启谷歌验证、白名单操作等场景
     */
    @Override
    public String emailValidCodeNew(UserLoginReq req) {
        // 1. 参数校验
        if (StringUtils.isBlank(req.getOperationType())) {
            return WebApiResultType.ParameterError.code;
        }
        
        // 2. 获取邮箱地址和用户ID
        String email = "";
        String uid = "";
        String registerCode = req.getRegisterCode() == null ? "" : req.getRegisterCode();
        String token = req.getToken() == null ? "" : req.getToken();
        
        // 注册场景：优先从registerCode获取（registerCode就是邮箱）
        if (StringUtils.isNotBlank(registerCode)) {
            email = registerCode;
            // 如果有token，验证token是否有效
            if (StringUtils.isNotBlank(token)) {
                String registerKey = RedisPrefix.REGISTER_KEY + email;
                String redisToken = RedisClient.getString(registerKey);
                if (StringUtils.isBlank(redisToken) || !redisToken.equals(token)) {
                    return WebApiResultType.APPOperateTimeOut.code;
                }
            }
        } else if (StringUtils.isNotBlank(token)) {
            // 重置密码邮箱获取单独处理
            if (req.getOperationType().equals(MessageTypeAndTriggerEnum.RESET_PASSWORD.getTriggerValue())) {
                String redisEmail = RedisClient.getString(RedisPrefix.TOKEN_FIND_PASSWORD + token);
                if (redisEmail == null) {
                    return WebApiResultType.APPOperateTimeOut.code;
                }
                email = redisEmail;
            } else {
                // 从临时缓存或正式token中获取user
                Object userJsonStr = RedisClient.getString(RedisPrefix.TOKEN_TEST + token);
                if (userJsonStr == null) {
                    // 根据token获取user
                    userJsonStr = RedisClient.getString(RedisPrefix.TOKEN_USER + token);
                    if (userJsonStr == null) {
                        return WebApiResultType.APPOperateTimeOut.code;
                    }
                }
                User user = JSON.parseObject(userJsonStr.toString(), User.class);
                uid = user.getId().toString();
                email = user.getEmail();
            }
        } else if (StringUtils.isNotBlank(req.getEmail())) {
            email = req.getEmail();
            // 外部输入的邮箱，校验邮箱格式
            if (!BaseService.emailCheck(req.getEmail())) {
                return WebApiResultType.EmailFormatError.code;
            }
            // 注册场景：判断邮箱是否已注册（如果已注册，不允许发送验证码）
            if (OperationType.RegistByEmail.getValue().equals(req.getOperationType())) {
                User existUser = userMapper.getUserByEmail(req.getEmail());
                if (existUser != null) {
                    return WebApiResultType.RegisteredEmail.code;
                }
            }
        } else {
            return WebApiResultType.ParameterError.code;
        }
        
        if (StringUtils.isBlank(email)) {
            return WebApiResultType.ParameterError.code;
        }
        
        // 3. 验证邮箱格式
        if (!BaseService.emailCheck(email)) {
            return WebApiResultType.EmailFormatError.code;
        }
        
        // 4. 注册场景：判断邮箱是否已注册（如果已注册，不允许发送验证码）
        if (OperationType.RegistByEmail.getValue().equals(req.getOperationType())) {
            User existUser = userMapper.getUserByEmail(email);
            if (existUser != null) {
                return WebApiResultType.RegisteredEmail.code;
            }
        }
        
        // 5. 检查邮箱是否被冻结
        if (isEmailFrozen(email)) {
            log.warn("邮箱 {} 已被冻结，无法发送验证码", email);
            return WebApiResultType.ValidCodeAttemptExceeded.code;
        }
        
        // 6. 频繁发送检查：使用单独的key，过期时间60秒
        String sendIntervalKey = RedisPrefix.REDIS_PRE_KEY + "send_interval_" + req.getOperationType() + email;
        Object sendInterval = RedisClient.getString(sendIntervalKey);
        if (sendInterval != null) {
            return WebApiResultType.SmsSendFrequently.code;
        }
        
        // 7. 生成验证码
        String code = BaseService.createValidateCode(Constants.CHECK_CODE_LENGTH);
        
        // 8. 获取语言
        String langKey = BaseService.getLangKey();
        
        // 9. 异步发送邮件验证码
        if (BaseService.emailCheck(email)) {
            try {
                // 占位符替换参数准备
                Map<String, Object> params = getMessageParams(req, code);
                params.put(TemplateCodeEnum.EXCHANGE_NAME.getValue(), Constants.EXCHANGE_NAME);
                params.put(TemplateCodeEnum.VERIFICATION_CODE.getValue(), code);
                // 白名单操作需要额外准备参数
                if (req.getOperationType().equals(MessageTypeAndTriggerEnum.WITHDRAW_ADDRESS_WHITELIST.getTriggerValue())) {
                    // 白名单操作类型
                    // 1.从参数获取类型
                    Object operation = req.getWhiteJasonParams() != null ? req.getWhiteJasonParams().get("operation") : null;
                    if (operation != null) {
                        // 2.通过枚举匹配语言code
                        WhiteOperationType whiteOpType = WhiteOperationType.getByValue((String) operation);
                        if (whiteOpType != null) {
                            String langCode = whiteOpType.getCode();
                            params.put(TemplateCodeEnum.OPERATION.getValue(),
                                    returnCodeLanguageService.getByCodeAndLangKey(langCode));
                        }
                        // 白名单地址
                        Object whiteAddress = req.getWhiteJasonParams().get("whiteAddress");
                        if (whiteAddress != null) {
                            params.put(TemplateCodeEnum.BLOCKCHAIN_ADDRESS.getValue(), whiteAddress);
                        }
                    }
                }
                // 异步发送邮件
                sendMessageService.sendMessageAsync(MessageTypeAndTriggerEnum.getTypeByTrigger(req.getOperationType()),
                        req.getOperationType(), params, uid, email, langKey);
            } catch (Exception e) {
                log.error("发送邮件验证码失败: email={}, error={}", email, e.getMessage(), e);
                return WebApiResultType.EmailSendError.code;
            }
        }

        // 10. 设置频繁发送检查key，过期时间60秒
        RedisClient.setAndExpire(sendIntervalKey, "1", Constants.SEND_CODE_INTERVAL, TimeUnit.SECONDS);

        // 11. 将验证码存入redis，过期时间10分钟
        // 验证码存放Key调整，需要与CMS一致
        VerifySceneToOperationType type = VerifySceneToOperationType.getByCode(req.getOperationType());
        if (type == null) {
            return WebApiResultType.ParameterError.code;
        }
        String cmsScene = type.getCode();
        String emailKey = RedisPrefix.REDIS_PRE_KEY + cmsScene + email;
        RedisClient.setAndExpire(emailKey, code, Constants.CHECK_CODE_TTL, TimeUnit.SECONDS);

        return WebApiResultType.Success.code;
    }

    /**
     * 获取消息参数
     */
    private Map<String, Object> getMessageParams(UserLoginReq req, String code) {
        Map<String, Object> params = new HashMap<>();
        params.put(TemplateCodeEnum.CODE.getValue(), code);
        params.put(TemplateCodeEnum.EXCHANGE_NAME.getValue(), Constants.EXCHANGE_NAME);
        // 添加现/修改提地址白名单验证,需要区块链地址
        if (MessageTypeAndTriggerEnum.WITHDRAW_ADDRESS_WHITELIST.getTriggerValue().equals(req.getOperationType())) {
            // 白名单地址参数在调用处处理
        }
        return params;
    }

    /**
     * 异步发送注册成功消息
     * 调用CMS统一发送接口发送注册成功欢迎信
     */
    @Async
    public void sendRegistrationSuccessMessage(Integer uid, String email) {
        try {
            List<String> emails = new ArrayList<>();
            emails.add(email);

            Map<String, Object> paramMap = new HashMap<>();
            paramMap.put("user_email", email); // 对应TemplateCodeEnum.USER_EMAIL
            paramMap.put("exchange_name", Constants.EXCHANGE_NAME); // 对应TemplateCodeEnum.EXCHANGE_NAME

            // 使用统一发送接口
            UnifiedSendReq unifiedSendReq = new UnifiedSendReq();
            unifiedSendReq.setCategory(CMS_CATEGORY_ACCOUNT_SECURITY);
            unifiedSendReq.setTriggerCondition(CMS_TRIGGER_REGISTER_SUCCESS);
            unifiedSendReq.setEmails(emails);
            unifiedSendReq.setParamMap(paramMap);
            unifiedSendReq.setLang(BaseService.getLangKey());
            unifiedSendReq.setDirect(false);
            unifiedSendReq.setRetry(0);

            cmsUnifiedSendClient.send(unifiedSendReq);
            log.info("发送注册成功消息成功: uid={}, email={}", uid, email);
        } catch (Exception e) {
            log.error("发送注册成功消息失败: uid={}, email={}, error={}", uid, email, e.getMessage(), e);
        }
    }

    /**
     * 验证昵称是否唯一（排除指定用户ID）
     */
    private boolean isNicknameUnique(String nickname, Integer excludeUserId) {
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getNickname, nickname);
        if (excludeUserId != null) {
            wrapper.ne(User::getId, excludeUserId);
        }
        return userMapper.selectCount(wrapper) == 0;
    }

    /**
     * 检查邮箱是否被冻结
     * @param email 邮箱
     * @return 是否被冻结
     */
    private boolean isEmailFrozen(String email) {
        if (StringUtils.isBlank(email)) {
            return false;
        }
        String frozenKey = RedisPrefix.EMAIL_FROZEN + email.trim();
        return RedisClient.existsKey(frozenKey);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<String> closeGoogleVerify(UserLoginReq req) {
        try {
            // 校验用户是否登录
            User user = BaseService.getUser();
            if (user == null) {
                return Result.fail(WebApiResultType.NotLogin.code, WebApiResultType.NotLogin.message);
            }

            // 校验参数
            if (StringUtils.isBlank(req.getGoogleCode())) {
                return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
            }

            boolean isOk = false;
            // 检查CMS模块验证标记，如果存在，则直接通过验证
            boolean cmsResult = BaseService.cmsCheck(VerifySceneType.CLOSE_GOOGLE.getCode(), user.getId(), user.getEmail());
            if (cmsResult) {
                isOk = true;
            } else {
                // 谷歌验证码校验
                if (StringUtils.isBlank(user.getGoogleAuthenticatorKey()) || StringUtils.isBlank(req.getGoogleCode())
                        || !NumberUtils.isNumber(req.getGoogleCode())) {
                    return Result.fail(WebApiResultType.GoogleCodeError.code, WebApiResultType.GoogleCodeError.message);
                } else {
                    GoogleAuthenticator authenticator = new GoogleAuthenticator();
                    isOk = authenticator.check_code(user.getGoogleAuthenticatorKey(), Long.parseLong(req.getGoogleCode()), System.currentTimeMillis());
                }
            }

            if (isOk) {
                // 验证通过，保存到数据库
                user.setGoogleAuthenticatorStatus(GoogleAuthStatus.DISABLED.getCode());
                user.setGoogleAuthenticatorKey("");
                user.setMtime(LocalDateTime.now(ZoneOffset.UTC));
                userMapper.updateById(user);

                // 重新从数据库获取最新用户信息
                user = this.getById(user.getId());
                final User finalUser = user;

                // 更新用户信息到缓存(多端)
                String hashKey = RedisPrefix.USER_TOKEN_LIST + user.getId();
                Map<Object, Object> userMap = RedisClient.hmget(hashKey);
                if (userMap != null) {
                    userMap.forEach((key, value) -> {
                        String token = (String) value;
                        String source = (String) key;
                        String userTokenKey = RedisPrefix.TOKEN_USER + token;
                        if (ClientType.APP.getCode().equals(source)) {
                            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.APP_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                        } else if (ClientType.WEB.getCode().equals(source)) {
                            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.WEB_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
                        } else {
                            RedisClient.setAndExpire(userTokenKey, JSON.toJSONString(finalUser), Constants.TOKEN_TTL, TimeUnit.SECONDS);
                        }
                    });
                }

                // 更新当前请求的 attribute
                if (request != null) {
                    request.setAttribute("user", JSON.toJSONString(finalUser));
                }

                // 消息发送
                try {
                    // 参数准备
                    Map<String, Object> paramMap = new HashMap<>();
                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                    // 获取当前时间（UTC时区）
                    LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
                    paramMap.put(TemplateCodeEnum.CURRENT_TIME.getValue(), now.format(formatter));
                    paramMap.put(TemplateCodeEnum.OPERATION_TYPE.getValue(), WebApiResultType.CLOSE_GOOGLE.message);
                    sendMessageService.sendMessageAsync(MessageTypeAndTriggerEnum.TWO_FACTOR_AUTHENTICATION.getTypeValue(),
                            MessageTypeAndTriggerEnum.TWO_FACTOR_AUTHENTICATION.getTriggerValue(),
                            paramMap, user.getId().toString(), user.getEmail(), BaseService.getLangKey());
                } catch (Exception e) {
                    log.error("发送消息失败", e);
                }

                // 修改成功，根据配置冻结提现
                validCodeApiService.lockWithdraw(user);

                return Result.success(WebApiResultType.Success.message);
            } else {
                return Result.fail(WebApiResultType.GoogleCodeError.code, WebApiResultType.GoogleCodeError.message);
            }
        } catch (Exception e) {
            log.error("closeGoogleVerify exception = {}", e);
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        }
    }

    /**
     * Google验证前生成GoogleKey
     * Google Key is generated before Google verifies
     */
    @Override
    public Result<GoogleAuthenticatorResp> toOpenGoogleAuthenticator() {
        GoogleAuthenticatorResp resp = new GoogleAuthenticatorResp();
        try {
            /** Verify that the user is logged in 校验用户是否登录 */
            User user = BaseService.getUser();
            if (user == null) {
                return Result.fail(WebApiResultType.NotLogin.code, returnCodeLanguageService.getByCodeAndLangKey(WebApiResultType.getConfigKeyByValue(WebApiResultType.NotLogin.code)));
            }
            /** If the Google authentication key is null, it means that it has not been enabled before, and the key is regenerated
             *  如果谷歌认证key为null,代表以前没有开启过,重新生成key */
            if (StringUtils.isBlank(user.getGoogleAuthenticatorKey())) {
                String googleUser = user.getMobileNumber();
                if (StringUtils.isNotBlank(user.getEmail())) {
                    googleUser = user.getEmail();
                }

                String secret = GoogleAuthenticator.generateSecretKey();
                String qrCode = GoogleAuthenticator.getQRBarcode(googleUser, secret);
                String img = ZxingUtils.getQRCodeImge(qrCode, 100);

                resp.setGoogleUser(googleUser);
                resp.setGoogleKey(secret);
                resp.setGoogleImg("data:image/png;base64," + img);
            }
            return Result.success(returnCodeLanguageService.getByCodeAndLangKey(WebApiResultType.getConfigKeyByValue(WebApiResultType.Success.code)), resp);
        } catch (Exception e) {
            log.error("toOpenGoogleAuthenticator exception = ", e);
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        }
    }

    @Override
    public Result<UserLoginResp> resetPassword(UserLoginReq req) {
        try {
            UserLoginResp resp = new UserLoginResp();
            // 参数校验
            if (StringUtils.isBlank(req.getEmail()) || !req.getEmail().contains(Constants.EMAIL_SPECIAL)) {
                return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
            }
            // 获取用户
            User user = userMapper.getUserByEmail(req.getEmail());
            if (user == null) {
                return Result.fail(WebApiResultType.UserDoesNotExist.code, WebApiResultType.UserDoesNotExist.message);
            }
            // 检查用户是否注销
            if (user.getStatus() != null && user.getStatus().equals(UserStatus.DELETED.getCode())) {
                return Result.fail(WebApiResultType.UserLoggedOut.code, WebApiResultType.UserLoggedOut.message);
            }
            Integer uid = user.getId();
            // 生成token
            String token = BaseService.createToken(uid);
            // 存入redis，过期时间5分钟
            RedisClient.setAndExpire(RedisPrefix.TOKEN_FIND_PASSWORD + token, req.getEmail(), 300L, TimeUnit.SECONDS);
            if (user.getGoogleAuthenticatorStatus() != null && user.getGoogleAuthenticatorStatus().equals(GoogleAuthStatus.ENABLED.getCode())) {
                resp.setIsGoogleAuth(String.valueOf(GoogleAuthStatus.ENABLED.getCode()));
            } else {
                resp.setIsGoogleAuth(String.valueOf(GoogleAuthStatus.DISABLED.getCode()));
            }
            resp.setToken(token);
            return Result.success(resp);
        } catch (Exception e) {
            log.error("resetPassword exception = {}", e);
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        }
    }

    @Override
    public Result<String> resetPasswordCheckCode(UserLoginReq req) {
        try {
            // 检验参数
            if (StringUtils.isBlank(req.getToken()) || StringUtils.isBlank(req.getEmailCode())) {
                return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
            }
            // 从缓存获取邮箱
            String email = RedisClient.getString(RedisPrefix.TOKEN_FIND_PASSWORD + req.getToken());
            if (StringUtils.isBlank(email)) {
                return Result.fail(WebApiResultType.APPOperateTimeOut.code, WebApiResultType.APPOperateTimeOut.message);
            }
            boolean isValid = false;
            // 检查CMS模块验证标记，如果存在，则直接通过验证
            boolean cmsResult = BaseService.cmsCheck(VerifySceneType.FIND_PASSWORD.getCode(), null, email);
            if (cmsResult) {
                isValid = true;
            } else {
                // 使用统一的验证码校验方法，包含防暴力破解逻辑
                isValid = validCodeApiService.checkEmailValidateCode(email, req.getEmailCode(), OperationType.FindPassword.getValue());
            }
            if (!isValid) {
                // 检查是否被冻结
                if (isEmailFrozen(email)) {
                    return Result.fail(WebApiResultType.ValidCodeAttemptExceeded.code, 
                        WebApiResultType.ValidCodeAttemptExceeded.message);
                }
                return Result.fail(WebApiResultType.ValidateCodeError.code, 
                    WebApiResultType.ValidateCodeError.message);
            }
            User user = userMapper.getUserByEmail(email);
            if (user == null) {
                return Result.fail(WebApiResultType.UserDoesNotExist.code, WebApiResultType.UserDoesNotExist.message);
            }
            // 存放缓存，过期时间5分钟
            RedisClient.setAndExpire(RedisPrefix.FIND_PASSWORD + req.getToken(), user.getId().toString(), 300L, TimeUnit.SECONDS);
            return Result.success(WebApiResultType.Success.message);
        } catch (Exception e) {
            log.error("resetPasswordCheckCode exception = {}", e);
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<String> resetPasswordUpdate(UserLoginReq req) {
        try {
            // 校验参数
            if (StringUtils.isBlank(req.getToken()) || StringUtils.isBlank(req.getLoginPword())) {
                return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
            }
            String uidStr = RedisClient.getString(RedisPrefix.FIND_PASSWORD + req.getToken());
            if (StringUtils.isBlank(uidStr)) {
                return Result.fail(WebApiResultType.APPOperateTimeOut.code, WebApiResultType.APPOperateTimeOut.message);
            }
            User user = this.getById(Integer.parseInt(uidStr));
            if (user == null) {
                return Result.fail(WebApiResultType.UserDoesNotExist.code, WebApiResultType.UserDoesNotExist.message);
            }
            // 判断资金密码与新密码不可相同
            String hashPwd = encryptUserPassword(req.getLoginPword(), user.getId());
            if (StringUtils.isNotBlank(user.getCapitalPword()) && hashPwd.equals(user.getCapitalPword())) {
                return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
            }
            user.setLoginPword(hashPwd);
            user.setMtime(LocalDateTime.now(ZoneOffset.UTC));
            userMapper.updateById(user);
            User loginUser = userMapper.selectById(user.getId());
            if (loginUser == null) {
                return Result.fail(WebApiResultType.UpdateError.code, WebApiResultType.UpdateError.message);
            }
            // 删除缓存
            RedisClient.deleteKey(RedisPrefix.FIND_PASSWORD + req.getToken(), RedisPrefix.TOKEN_FIND_PASSWORD + req.getToken());
            
            // 修改成功，根据配置冻结提现
            validCodeApiService.lockWithdraw(user);
            
            // 如果修改登录密码之后移动端和pc端都退出
            Map<Object, Object> map = RedisClient.hmget(RedisPrefix.USER_TOKEN_LIST + loginUser.getId());
            if (map != null && !map.isEmpty()) {
                map.forEach((k, v) -> {
                    String token = (String) v;
                    RedisClient.deleteKey(RedisPrefix.TOKEN_USER + token);
                });
                log.info("修改密码，删除token_list,用户ID:{}", user.getId());
                RedisClient.deleteKey(RedisPrefix.USER_TOKEN_LIST + loginUser.getId());
            }
            return Result.success(WebApiResultType.Success.message);
        } catch (Exception e) {
            log.error("resetPasswordUpdate exception = {}", e);
            return Result.fail(WebApiResultType.SystemError.code, WebApiResultType.SystemError.message);
        }
    }

    /**
     * 第四步：提交密码和邀请码（注册完成）
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<UserLoginResp> confirmPwd(UserLoginReq req) {
        String registerCode = req.getRegisterCode() == null ? "" : req.getRegisterCode();
        String token = req.getToken() == null ? "" : req.getToken();
        String loginPword = req.getLoginPword() == null ? "" : req.getLoginPword();
        String newPassword = req.getNewPassword() == null ? "" : req.getNewPassword();
        //Invitation code 邀请码
        String invitedCode = req.getInvitedCode() == null ? "" : req.getInvitedCode();
        try {
            //Parameter validation 参数校验
            if (StringUtils.isBlank(loginPword) || StringUtils.isBlank(newPassword)) {
                return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
            }
            if (registerCode.isEmpty() && token.isEmpty()) {
                return Result.fail(WebApiResultType.ParameterError.code, WebApiResultType.ParameterError.message);
            }
            if (!loginPword.equals(newPassword)) {
                return Result.fail(WebApiResultType.TowPasswordDifferent.code, WebApiResultType.TowPasswordDifferent.message);
            }
            
            // 验证token（如果提供了token）
            if (StringUtils.isNotBlank(token) && StringUtils.isNotBlank(registerCode)) {
                String registerKey = RedisPrefix.REGISTER_KEY + registerCode;
                String redisToken = RedisClient.getString(registerKey);
                if (StringUtils.isBlank(redisToken) || !redisToken.equals(token)) {
                    return Result.fail(WebApiResultType.APPOperateTimeOut.code, WebApiResultType.APPOperateTimeOut.message);
                }
            }
            
            // 验证CMS验证标记（第三步验证通过后，CMS会在Redis中设置标记）
            if (StringUtils.isNotBlank(registerCode)) {
                boolean cmsVerifyPassed = BaseService.cmsCheck(VerifySceneType.REGISTER_AND_LOGIN.getCode(), null, registerCode);
                if (!cmsVerifyPassed) {
                    return Result.fail(WebApiResultType.ValidateCodeError.code, WebApiResultType.ValidateCodeError.message);
                }
            }
            
            // 邀请码验证（如果提供了邀请码）
            Long l = null;
            try {
                if (StringUtils.isNotBlank(invitedCode)) {
                    // 先尝试从share_link表查询（如果有ShareLinkMapper）
                    // l = shareLinkMapper.selectUidByInviteCode(invitedCode);
                }
            } catch (Exception e) {
                log.error("还没有开启合伙人", e);
            }
            // 邀请码验证：如果user_ext表中没有，且share_link表中也没有，则验证失败
            if (StringUtils.isNotBlank(invitedCode) && userExtMapper.selectCountByInviteCode(invitedCode) <= 0 && null == l) {
                return Result.fail(WebApiResultType.InviteCodeError.code, WebApiResultType.InviteCodeError.message);
            }
            
            User user = new User();
            user.setMobileNumber(registerCode);
            user.setEmail(registerCode);
            user.setLoginPword(loginPword);
            
            // 开始注册
            log.info("======开始注册：email={}, mobileNumber={}", registerCode, registerCode);
            user = registerEmailSubmit(user, "", invitedCode);
            
            if (user != null) {
                // 创建邀请链路
                if (StringUtils.isNotBlank(invitedCode)) {
                    createAgentUser(invitedCode, user.getId());
                }
                
                // 异步发送注册成功消息
                log.info("======发送注册消息开始");
                try {
                    sendRegistrationSuccessMessage(user.getId(), user.getEmail());
                } catch (Exception e) {
                    log.error("sendRegistrationSuccessMessage error", e);
                }
                
                request.setAttribute("resultData", user);
                return startLogin(request, user);
            } else {
                return Result.fail(WebApiResultType.RegisteredEmail.code, WebApiResultType.RegisteredEmail.message);
            }
        } catch (Exception e) {
            log.error("confirm_pwd ex ", e);
            // 发送告警（可选，暂时注释）
            // String errorMsg = String.format("注册流程异常: registerCode=%s, error=%s", registerCode, e.getMessage());
            // alertUtil.sendCommonAlert("用户注册", errorMsg, "注册流程异常", "critical");
            throw new RuntimeException(e);
        }
    }

    /**
     * 通过邮箱注册提交
     */
    @Transactional(rollbackFor = Exception.class)
    public User registerEmailSubmit(User user, String numberCode, String invitedCode) {
        log.info("======通过邮箱注册开始");
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getEmail, user.getEmail());
        if (userMapper.selectCount(wrapper) > 0) {
            // 该邮箱已经注册
            return null;
        }
        String password = user.getLoginPword();

        user.setCountryCode("");
        user.setMobileNumber("");
        user.setCapitalPword("");
        // 注意：User实体类中没有authType、authLevel、lockexpireTime字段，已删除
        user.setNickname(user.getEmail());
        user.setLoginStatus(LoginStatus.NORMAL.getCode());
        user.setMobileAuthenticatorStatus(MobileAuthStatus.DISABLED.getCode());
        user.setExcStatus(ExcStatus.NORMAL.getCode());
        user.setWithdrawStatus(WithdrawStatus.NORMAL.getCode());
        user.setLoginPword("");
        user.setCtime(LocalDateTime.now(ZoneOffset.UTC));
        user.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        userMapper.insert(user);
        User _user = userMapper.selectById(user.getId());
        _user.setLoginPword(encryptUserPassword(password, _user.getId()));
        userMapper.updateById(_user);
        
        // 创建用户扩展信息（使用传入的邀请码）
        createUserExt(_user, StringUtils.isNotBlank(invitedCode) ? invitedCode : "");

        // 创建账户（可选，暂时注释）
        // try {
        //     accountService.createAllAccount(user.getId());
        // } catch (Exception e) {
        //     log.info("初始化帐户出现重复创建帐户的异常，暂未找到原因，此处先做容错处理", e);
        // }
        
        return _user;
    }

    /**
     * 开始登录（注册完成后自动登录）
     */
    public Result<UserLoginResp> startLogin(HttpServletRequest request, User loginVoUser) {
        String langKey = BaseService.getLangKey();
        UserLoginResp resp = new UserLoginResp();
        User loginUser = this.getById(loginVoUser.getId());
        // Login method: 1: mobile phone number, 2: email, 3: WeChat, 4: QQ
        Integer loginType = LOGIN_TYPE_EMAIL;
        
        // 登录后处理
        afterLogin(getRemoteAddr(request), loginUser, loginType, true, BaseService.getClientType(), langKey, 
                request.getHeader("timezone"), request.getHeader("device-id"), request.getHeader("mobile-type"));
        
        //Create token 创建token
        String token = BaseService.createToken(loginUser.getId());
        resp.setUid(loginUser.getId());
        resp.setToken(token);
        resp.setQuicktoken(token);
        
        // 用户存入缓存
        String source = BaseService.getClientType();
        if ("app".equals(source)) {
            RedisClient.setAndExpire(RedisPrefix.TOKEN_USER + token, JSON.toJSONString(loginUser), Constants.APP_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
        } else if ("web".equals(source)) {
            RedisClient.setAndExpire(RedisPrefix.TOKEN_USER + token, JSON.toJSONString(loginUser), Constants.WEB_LOGIN_EXPIRE_TIME, TimeUnit.SECONDS);
        } else {
            RedisClient.setAndExpire(RedisPrefix.TOKEN_USER + token, JSON.toJSONString(loginUser), Constants.TOKEN_TTL, TimeUnit.SECONDS);
        }
        
        // 通过Hash保存用户登录方式与token,K-user_token_list_uid,HASH:K-登录方式（APP,WEB）,V-token
        RedisClient.hset(RedisPrefix.USER_TOKEN_LIST + loginUser.getId(), source, token);
        
        // 检查注册token是否存在，存在则删除
        String oldTokenKey = RedisPrefix.REGISTER_KEY + loginUser.getEmail();
        String oldToken = RedisClient.getString(oldTokenKey);
        if (StringUtils.isNotBlank(oldToken)) {
            RedisClient.deleteKey(oldTokenKey);
        }
        
        // 发送MQ（可选，暂时注释）
        // try {
        //     UserCreateMqDto dto = new UserCreateMqDto();
        //     dto.setUid(loginUser.getId());
        //     dto.setEmail(loginUser.getEmail());
        //     dto.setMessageId(UUID.randomUUID().toString());
        //     dto.setCreateTime(LocalDateTime.now(ZoneOffset.UTC));
        //     dto.setSource("用户注册");
        //     // 发送RocketMQ消息
        // } catch (Exception e) {
        //     log.error("发送注册RocketMQ消息失败, uid={}, error={}", loginUser.getId(), e.getMessage(), e);
        // }
        
        return Result.success(resp);
    }

    /**
     * 登录后处理
     */
    public void afterLogin(String ip, User loginUser, Integer loginType, boolean loginSuc, String systemType, 
                          String langkey, String timeZone, String deviceId, String mobileModelType) {
        // 更新用户最后登录时间
//        loginUser.setLastLoginTime(LocalDateTime.now(ZoneOffset.UTC));
//        this.updateById(loginUser);
        
        // 新增登录历史
        this.addLoginHistory(ip, loginUser, loginType, loginSuc, systemType, timeZone, deviceId, mobileModelType);
    }

    /**
     * 获取远程IP地址
     */
    public String getRemoteAddr(HttpServletRequest request) {
        String ip = request.getHeader("X-Forwarded-For");
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("X-Real-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getHeader("WL-Proxy-Client-IP");
        }
        if (ip == null || ip.isEmpty() || "unknown".equalsIgnoreCase(ip)) {
            ip = request.getRemoteAddr();
        }
        // 处理多个IP的情况，取第一个
        if (ip != null && ip.contains(",")) {
            ip = ip.split(",")[0].trim();
        }
        return ip;
    }

    /**
     * 添加登录历史
     */
    private HistoryLogin addLoginHistory(String ip, User loginUser,
                                         Integer loginType, boolean loginSuc, String systemType, String timeZone, String deviceId, String mobileModelType) {
        HistoryLogin historyLogin = new HistoryLogin();
        historyLogin.setUid(loginUser.getId());
        historyLogin.setLgType(loginType);
        
        // 根据systemType确定登录平台：1：WEB，2：H5，3：APP
        // systemType可能是 "web", "app", "h5" 等
        int lgPlatform = LOGIN_PLATFORM_WEB; // 默认WEB
        if (StringUtils.isNotBlank(systemType)) {
            String systemTypeLower = systemType.toLowerCase();
            if ("app".equals(systemTypeLower) || "ios".equals(systemTypeLower) || "android".equals(systemTypeLower)) {
                lgPlatform = LOGIN_PLATFORM_APP;
            } else if ("h5".equals(systemTypeLower)) {
                lgPlatform = LOGIN_PLATFORM_H5;
            } else {
                lgPlatform = LOGIN_PLATFORM_WEB;
            }
        }
        historyLogin.setLgPlatform(lgPlatform);
        
        historyLogin.setLgSystem(systemType);
        historyLogin.setLgIp(ip);
        // 登录状态：1：成功，2：失败
        int lgStatus = loginSuc ? LOGIN_STATUS_SUCCESS : LOGIN_STATUS_FAILED;
        historyLogin.setLgStatus(lgStatus);
        historyLogin.setLgInTime(LocalDateTime.now(ZoneOffset.UTC));
        historyLogin.setTimeZone(timeZone);
        
        if (StringUtils.isNotBlank(deviceId)) {
            historyLogin.setDeviceId(deviceId);
        }
        if (StringUtils.isNotBlank(mobileModelType)) {
            historyLogin.setMobileModelType(mobileModelType);
        }
        
        historyLoginMapper.insert(historyLogin);
        return historyLogin;
    }
}


