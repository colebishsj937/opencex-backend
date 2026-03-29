package com.user.service;

import com.user.entity.User;

/**
 * 验证码服务接口
 */
public interface ValidCodeApiService {
    /**
     * 邮箱验证码校验
     * @param email 邮箱
     * @param code 验证码
     * @param type 操作类型
     * @return 是否验证通过
     */
    boolean checkEmailValidateCode(String email, String code, String type);

    /**
     * 修改成功，根据配置冻结提现
     * @param user 用户
     */
    void lockWithdraw(User user);
}

