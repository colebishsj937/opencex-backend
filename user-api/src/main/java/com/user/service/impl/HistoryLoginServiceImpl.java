package com.user.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.user.entity.HistoryLogin;
import com.user.entity.User;
import com.user.enums.LoginTypeEnum;
import com.user.mapper.HistoryLoginMapper;
import com.user.service.HistoryLoginService;
import com.user.util.BaseService;
import com.user.util.Constants;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/**
 * 登录历史表服务实现类
 */
@Service
public class HistoryLoginServiceImpl extends ServiceImpl<HistoryLoginMapper, HistoryLogin> implements HistoryLoginService {

    @Override
    public void addHistoryLogin(User user, String mobileNumber, Integer status, String remark) {
        HistoryLogin login = new HistoryLogin();
        login.setUid(user.getId());
        login.setLgType(mobileNumber != null && mobileNumber.contains(Constants.EMAIL_SPECIAL) ? LoginTypeEnum.EMAIL.getValue() : LoginTypeEnum.PHONE.getValue());
        login.setLgPlatform(1); // 默认WEB平台
        login.setLgSystem(BaseService.getClientType());
        login.setLgStatus(status);
        String ip = BaseService.getClientRemoteIp();
        if (ip != null && !ip.trim().isEmpty()) {
            login.setLgIp(ip);
        }
        login.setLgInTime(LocalDateTime.now(ZoneOffset.UTC));
        login.setTimeZone(BaseService.getTimeZone());
        login.setDeviceId(BaseService.getDeviceId());
        login.setRemark(remark);
        login.setMobileModelType(BaseService.getMobileType());
        // 保存登录历史记录
        this.save(login);
    }

    @Override
    public HistoryLogin findByIPAndDeviceId(Integer uid, String deviceId, String clientRemoteIp) {
        LambdaQueryWrapper<HistoryLogin> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HistoryLogin::getUid, uid);
        wrapper.eq(HistoryLogin::getLgStatus, 1); // 登录成功
        if (StringUtils.isNotBlank(clientRemoteIp)) {
            wrapper.eq(HistoryLogin::getLgIp, clientRemoteIp);
        }
        if (StringUtils.isNotBlank(deviceId)) {
            wrapper.eq(HistoryLogin::getDeviceId, deviceId);
        }
        wrapper.orderByDesc(HistoryLogin::getId);
        wrapper.last("limit 1");
        return this.getOne(wrapper);
    }
}

