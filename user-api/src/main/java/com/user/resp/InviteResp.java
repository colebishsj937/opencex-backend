package com.user.resp;

import lombok.Data;

/**
 * 邀请信息响应
 */
@Data
public class InviteResp {
    private String inviteCode; // 邀请码
    private String inviteUrl; // 邀请链接
    private String inviteQrCode; // 邀请二维码
}

