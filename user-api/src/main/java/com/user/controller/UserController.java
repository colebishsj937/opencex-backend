package com.user.controller;

import com.user.req.UserLoginReq;
import com.user.resp.GoogleAuthenticatorResp;
import com.user.service.UserService;
import com.user.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 用户控制器
 */
@RestController
@RequestMapping("/v1/user")
public class UserController {

    @Autowired
    private UserService userService;

    /**
     * 开启Google认证
     * Open the Google Authentication
     */
    @PostMapping(value = "/google_verify")
    public Result<String> googleVerify(@RequestBody UserLoginReq req) {
        return userService.googleVerify(req);
    }

    /**
     * 关闭Google认证
     * Close the Google Authentication
     */
    @PostMapping(value = "/close_google_verify")
    public Result<String> closeGoogleVerify(@RequestBody UserLoginReq req) {
        return userService.closeGoogleVerify(req);
    }

    /**
     * Google验证前生成GoogleKey
     * Google Key is generated before Google verifies
     */
    @PostMapping(value = "/toopen_google_authenticator")
    public Result<GoogleAuthenticatorResp> toOpenGoogleAuthenticator() {
        return userService.toOpenGoogleAuthenticator();
    }
}

