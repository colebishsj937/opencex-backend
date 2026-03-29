package com.user.req;

import lombok.Data;

import java.util.Map;

/**
 * 用户登录请求
 */
@Data
public class UserLoginReq {

    private String loginPword;
    private String mobileNumber;
    private String email;
    private String token;
    private String operationType;
    private String smsAuthCode;
    private String googleCode;
    private String newLoginPword;
    // 邀请码
    private String invitedCode;
    private String channelCode;
    private String auth_type;
    private String email_auth;
    private String mobile_auth;
    private String country;
    private String mobile;
    private String numberCode;
    private String registerCode;
    private String newPassword;
    private String googleKey;
    private String loginPwd;
    private String emailCode;
    private String emailAuthCode;
    private String checkType; // 验证类型：1-谷歌，3-邮箱
    // 白名单操作参数
    private Map<String, Object> whiteJasonParams;
}


