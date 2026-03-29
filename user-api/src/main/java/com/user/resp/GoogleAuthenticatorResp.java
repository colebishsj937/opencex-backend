package com.user.resp;

import lombok.Data;

import java.io.Serializable;

/**
 * 谷歌验证器响应
 */
@Data
public class GoogleAuthenticatorResp implements Serializable {

    private String googleUser;

    private String googleKey;

    private String googleImg;
}

