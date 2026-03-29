package com.user.controller;

import com.user.enums.WebApiResultType;
import com.user.req.UserLoginReq;
import com.user.req.UserReq;
import com.user.req.WithdrawAddrReq;
import com.user.resp.InviteResp;
import com.user.resp.UserInfoResp;
import com.user.resp.WithdrawAddrResp;
import com.user.service.UserService;
import com.user.util.Result;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 通用用户控制器
 * 处理需要token但不需要签名的请求
 */
@RestController
@RequestMapping("/v1/common/")
public class CommonController {

    @Autowired
    private UserService userService;

    /**
     * 登出 - 需要token，不需要签名
     */
    @PostMapping("/logout")
    public Result<String> logout() {
        return userService.logout();
    }

    /**
     * 获取用户信息 - 需要token，不需要签名
     */
    @GetMapping("/info")
    public Result<UserInfoResp> getUserInfo() {
        return userService.getUserInfo();
    }

    /**
     * 更新头像 - 需要token，不需要签名
     */
    @PostMapping("/update_picture")
    public Result<String> updatePicture(@RequestBody UserReq req) {
        return userService.updatePicture(req);
    }

    /**
     * 更新昵称 - 需要token，不需要签名
     */
    @PostMapping("/update_nickname")
    public Result<String> updateNickname(@RequestBody UserReq req) {
        return userService.updateNickname(req);
    }

    /**
     * 更新个人简介 - 需要token，不需要签名
     */
    @PostMapping("/update_signature")
    public Result<String> updateSignature(@RequestBody UserReq req) {
        return userService.updateSignature(req);
    }

    /**
     * 更新语言偏好 - 需要token，不需要签名
     */
    @PostMapping("/update_lang")
    public Result<String> updateLangKey(@RequestBody UserReq req) {
        return userService.updateLangKey(req);
    }

    /**
     * 更新通知设置 - 需要token，不需要签名
     */
    @PostMapping("/update_notify_types")
    public Result<String> updateNotifyTypes(@RequestBody UserReq req) {
        return userService.updateNotifyTypes(req);
    }

    /**
     * 获取邀请信息 - 需要token，不需要签名
     */
    @GetMapping("/invite/info")
    public Result<InviteResp> getInviteInfo() {
        return userService.getInviteInfo();
    }

    /**
     * 添加提币地址 - 需要token，不需要签名
     */
    @PostMapping("/withdraw_addr/add")
    public Result<String> addWithdrawAddr(@RequestBody WithdrawAddrReq req) {
        return userService.addWithdrawAddr(req);
    }

    /**
     * 删除提币地址 - 需要token，不需要签名
     */
    @PostMapping("/withdraw_addr/delete")
    public Result<String> deleteWithdrawAddr(@RequestParam Long id) {
        return userService.deleteWithdrawAddr(id);
    }

    /**
     * 获取提币地址列表 - 需要token，不需要签名
     */
    @GetMapping("/withdraw_addr/list")
    public Result<List<WithdrawAddrResp>> getWithdrawAddrList() {
        return userService.getWithdrawAddrList();
    }

}

