package com.user.req;

import lombok.Data;

/**
 * 用户请求
 */
@Data
public class UserReq {
    // 头像
    private String pictureUrl;
    // 昵称
    private String nickname;
    // 个性签名
    private String signatureData;
    // 通知类型
    private String notifyTypes;
    private String lang;
    private String time;
    private String uid;
    private String langKey; // 语言偏好
}

