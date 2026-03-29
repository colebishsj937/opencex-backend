package com.user.controller;

import com.user.enums.WebApiResultType;
import com.user.req.UserLoginReq;
import com.user.resp.UserLoginResp;
import com.user.service.UserService;
import com.user.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 公开接口控制器
 * 处理不需要token的请求
 */
@RestController
@RequestMapping("/v1/public")
public class PublicController {

    @Autowired
    private UserService userService;

    /**
     * 用户登录 - 不需要token+签名
     */
    @PostMapping("/login_in")
    public Result<UserLoginResp> login(@RequestBody UserLoginReq req) {
        return userService.login(req);
    }

    /**
     * 确认登录（验证码验证）- 不需要token+签名
     */
    @PostMapping("/confirm_login")
    public Result<UserLoginResp> confirmLogin(@RequestBody UserLoginReq req) {
        return userService.confirmLogin(req);
    }

    /**
     * 第一步：用户注册 - 校验注册基础参数
     * 不需要token+签名
     */
    @PostMapping("/register")
    public Result<UserLoginResp> register(@RequestBody UserLoginReq req) {
        return userService.register(req);
    }

    /**
     * 重置密码第一步（发送验证码）- 不需要token+签名
     */
    @PostMapping("/reset_password_step_one")
    public Result<UserLoginResp> resetPassword(@RequestBody UserLoginReq req) {
        return userService.resetPassword(req);
    }

    /**
     * 重置密码第二步（验证验证码）- 不需要token+签名
     */
    @PostMapping("/reset_password_step_two")
    public Result<String> resetPasswordCheckCode(@RequestBody UserLoginReq req) {
        return userService.resetPasswordCheckCode(req);
    }

    /**
     * 重置密码第三步（更新密码）- 不需要token+签名
     */
    @PostMapping("/reset_password_step_three")
    public Result<String> resetPasswordUpdate(@RequestBody UserLoginReq req) {
        return userService.resetPasswordUpdate(req);
    }

    /**
     * 第四步：提交密码和邀请码（注册完成）- 不需要token+签名
     */
    @PostMapping("/confirm_pwd")
    public Result<UserLoginResp> confirmPwd(@RequestBody UserLoginReq req) {
        return userService.confirmPwd(req);
    }

    /**
     * 第二步：获取邮箱验证码 - 调用cms获取验证码
     * 不需要token+签名
     */
    @PostMapping("/emailValidCode_new")
    public Result<String> emailValidCodeNew(@RequestBody UserLoginReq req) {
        String resultCode = userService.emailValidCodeNew(req);
        return WebApiResultType.Success.code.equals(resultCode) ?
                Result.success(WebApiResultType.Success.message) :
                Result.fail(resultCode, WebApiResultType.ParameterError.message);
    }
}
