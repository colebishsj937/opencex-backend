package com.spot.service;

/**
 * 验证码服务接口
 */
public interface ValidCodeApiService {
    
    /**
     * 邮箱验证码校验
     *
     * @param email 邮箱
     * @param code 验证码
     * @param type 操作类型
     * @return 验证是否通过
     */
    boolean checkEmailValidateCode(String email, String code, String type);
}
