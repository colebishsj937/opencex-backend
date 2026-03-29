package com.user.enums;

import org.apache.commons.lang3.StringUtils;

/**
 * API返回结果类型枚举
 */
public enum WebApiResultType {
    Success("0", "rtSuccess", "成功"),
    LoginDataCheck("10000", "rtLoginDataCheck", "用户名或密码不能为空。"),
    SystemError("10001", "rtSystemError", "系统异常，请稍后重试。"),
    NotLogin("10002", "rtNotLogin", "用户未登录"),
    SmsSendFrequently("10005", "rtSmsSendFrequently", "发送过于频繁，稍后再试"),
    EmailFormatError("10006", "rtEmailFormatError", "邮箱格式错误"),
    EmailSendError("10007", "rtEmailSendError", "邮箱发送失败"),
    ValidateCodeError("10009", "rtValidateCodeError", "邮箱验证码不正确，请重新获取后再试"),
    OperateFail("10015", "rtOperateFail", "操作失败"),
    GoogleCodeError("10010", "rtGoogleCodeError", "谷歌校验码不正确"),
    UserDoesNotExist("10016", "rtUserDoesNotExist", "用户不存在"),
    UserLocked("10018", "rtUserLocked", "用户被冻结"),
    ParameterError("10020", "rtParameterError", "参数错误"),
    TokenInvalid("10021", "rtTokenInvalid", "用户在其他设备登陆或登陆信息失效"),
    RegisteredEmail("10023", "rtRegisteredEmail", "邮箱已注册"),
    InviteCodeError("10024", "rtInviteCodeError", "邀请码错误"),
    ValidCodeAttemptExceeded("100251", "ValidCodeAttemptExceeded", "验证码尝试次数过多，请24小时后再试"),
    LoginError("10026", "LoginError", "账户或密码错误，请输入正确的账户密码。"),
    LoginErrorNumber("10027", "LoginErrorNumber", "账户或密码错误，您还有%s次机会。"),
    RepeatLoginError("10028", "RepeatLoginError", "错误次数过多，为了账户安全，账号已被冻结，如有帮助请联系客服！"),
    PwdError("10050", "rtPwdError", "密码错误"),
    TowPasswordDifferent("10060", "towPasswordDifferent", "两个密码不一致"),
    NotOpenGoogle("10080", "rtNotOpenGoogle", "未开启谷歌验证"),
    NotOpenEmail("10082", "rtNotOpenEmail", "未开启邮箱验证"),
    APPOperateTimeOut("10092", "appOperateTimeOut", "您的操作已超时，请重新验证您的信息"),
    UserLoggedOut("110501", "UserLoggedOut", "用户已注销"),
    PrivateKeyNotExist("110052", "private.key.not.exist", "私钥不存在"),
    DecryptionFailed("110055", "decryption.failed", "解密失败"),
    UpdateError("110056", "update.error", "更新失败"),
    USER_NICKNAME_EXISTS("110057", "user.nickname.exists", "昵称已存在"),
    BIND_GOOGLE("200011", "开启", "bind_google"),
    CLOSE_GOOGLE("200012", "关闭", "close_google"),
    PASSWORD_ERROR_FIVE("200013","登录密码输入错误次数达到5次", "password_error_five"),
    ;

    public String code;
    public String configKey;
    public String message;

    WebApiResultType(String code, String configKey, String message) {
        this.code = code;
        this.configKey = configKey;
        this.message = message;
    }

    public String getCode() {
        return code;
    }

    public String getConfigKey() {
        return configKey;
    }

    public String getMessage() {
        return message;
    }

    /**
     * 通过value获取configKey
     */
    public static String getConfigKeyByValue(String code) {
        for (WebApiResultType t : WebApiResultType.values()) {
            if (StringUtils.isNotBlank(code) && t.code.equals(code)) {
                return t.configKey;
            }
        }
        return "";
    }
}


