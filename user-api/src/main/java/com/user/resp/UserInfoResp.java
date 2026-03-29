package com.user.resp;

import lombok.Data;

import java.util.List;

/**
 * 用户信息响应
 */
@Data
public class UserInfoResp {
    private Integer id;
    private String email;
    private String nickname;
    private String signatureInfo;
    private String pictureUrl;
    private String langKey; // 语言偏好
    private String notifyTypes; // 通知类型
    private List<WithdrawAddrResp> withdrawAddrs; // 提币地址列表
}

