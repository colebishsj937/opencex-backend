package com.user.resp;

import lombok.Data;

/**
 * 用户登录响应
 */
@Data
public class UserLoginResp {
    private Integer id;
    private String email;
    private String nickname;
    private String token;
    private Integer googleAuthenticatorStatus; // 是否开启谷歌验证
    private String checkType; // 需要的验证类型：1-谷歌，3-邮箱
    private String isGoogleAuth; // 是否开启谷歌验证（用于找回密码）

    private Integer uid;
    private String quicktoken;
    private String registerCode;
}


