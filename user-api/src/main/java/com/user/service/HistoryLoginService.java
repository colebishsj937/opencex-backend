package com.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.user.entity.HistoryLogin;
import com.user.entity.User;

/**
 * 登录历史表服务接口
 */
public interface HistoryLoginService extends IService<HistoryLogin> {
    
    /**
     * 添加登录历史
     */
    void addHistoryLogin(User user, String mobileNumber, Integer status, String remark);

    /**
     * 根据IP和设备ID查找登录历史
     */
    HistoryLogin findByIPAndDeviceId(Integer uid, String deviceId, String clientRemoteIp);
}

