package com.user.service;

import com.user.enums.VerifySceneType;

/**
 * 验证码服务接口
 */
public interface VerifyService {
    
    /**
     * 发送邮箱验证码
     */
    boolean sendEmailCode(String email, VerifySceneType sceneType, Long userId);
    
    /**
     * 验证邮箱验证码
     */
    boolean verifyEmailCode(String email, String code, VerifySceneType sceneType, Long userId);
    
    /**
     * 验证谷歌验证码
     */
    boolean verifyGoogleCode(String googleKey, String code, VerifySceneType sceneType, Long userId, String email);
    
    /**
     * 同时验证邮箱和谷歌验证码
     */
    boolean verifyBothCode(String googleCode, String emailCode, VerifySceneType sceneType, Long userId, String email, String googleKey);
}

