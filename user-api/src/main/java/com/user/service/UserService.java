package com.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.user.entity.User;
import com.user.req.UserLoginReq;
import com.user.req.UserReq;
import com.user.req.WithdrawAddrReq;
import com.user.resp.GoogleAuthenticatorResp;
import com.user.resp.InviteResp;
import com.user.resp.UserInfoResp;
import com.user.resp.UserLoginResp;
import com.user.util.Result;

/**
 * 用户服务接口
 */
public interface UserService extends IService<User> {
    
    /**
     * 用户登录
     */
    Result<UserLoginResp> login(UserLoginReq req);
    
    /**
     * 确认登录（验证码验证）
     */
    Result<UserLoginResp> confirmLogin(UserLoginReq req);
    
    /**
     * 用户注册（邮箱注册）
     */
    Result<UserLoginResp> register(UserLoginReq req);

    /**
     * 获取邮箱验证码（新版本，调用cms）
     */
    String emailValidCodeNew(UserLoginReq req);
    
    /**
     * 登出
     */
    Result<String> logout();
    
    /**
     * 获取用户信息
     */
    Result<UserInfoResp> getUserInfo();
    
    /**
     * 更新头像
     */
    Result<String> updatePicture(UserReq req);
    
    /**
     * 更新昵称
     */
    Result<String> updateNickname(UserReq req);
    
    /**
     * 更新个人简介
     */
    Result<String> updateSignature(UserReq req);
    
    /**
     * 更新语言偏好
     */
    Result<String> updateLangKey(UserReq req);
    
    /**
     * 更新通知设置
     */
    Result<String> updateNotifyTypes(UserReq req);
    
    /**
     * 开启Google认证
     * Open the Google Authentication
     */
    Result<String> googleVerify(UserLoginReq req);

    /**
     * 关闭谷歌验证
     */
    Result<String> closeGoogleVerify(UserLoginReq req);

    /**
     * 获取邀请信息
     */
    Result<InviteResp> getInviteInfo();
    
    /**
     * 添加提币地址
     */
    Result<String> addWithdrawAddr(WithdrawAddrReq req);
    
    /**
     * 删除提币地址
     */
    Result<String> deleteWithdrawAddr(Long id);
    
    /**
     * 获取提币地址列表
     */
    Result<java.util.List<com.user.resp.WithdrawAddrResp>> getWithdrawAddrList();

    /**
     * 重置密码第一步（发送验证码）
     */
    Result<UserLoginResp> resetPassword(UserLoginReq req);
    
    /**
     * 重置密码第二步（验证验证码）
     */
    Result<String> resetPasswordCheckCode(UserLoginReq req);
    
    /**
     * 重置密码第三步（更新密码）
     */
    Result<String> resetPasswordUpdate(UserLoginReq req);
    
    /**
     * 注册第四步：提交密码和邀请码（注册完成）
     */
    Result<UserLoginResp> confirmPwd(UserLoginReq req);

    /**
     * Google验证前生成GoogleKey
     * Google Key is generated before Google verifies
     */
    Result<GoogleAuthenticatorResp> toOpenGoogleAuthenticator();
}


