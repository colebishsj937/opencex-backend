package com.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 登录历史表实体类
 */
@Data
@TableName("history_login")
public class HistoryLogin {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Integer id;
    
    /**
     * UID
     */
    private Integer uid;
    
    /**
     * 登录方式，1：手机号，2：邮件，3：第三方
     */
    private Integer lgType;
    
    /**
     * 登录平台，1：WEB，2：H5，3：APP
     */
    private Integer lgPlatform;
    
    /**
     * 登录系统，例如：'android'，'ios'
     */
    private String lgSystem;
    
    /**
     * 登录IP
     */
    private String lgIp;
    
    /**
     * 登录状态，1：成功，2：失败
     */
    private Integer lgStatus;
    
    /**
     * 用户登录时间
     */
    private LocalDateTime lgInTime;
    
    /**
     * 用户此次登录的退出时间
     */
    private LocalDateTime lgOutTime;
    
    /**
     * 登录时区
     */
    private String timeZone;
    
    /**
     * 设备ID
     */
    private String deviceId;
    
    /**
     * 手机型号
     */
    private String mobileModelType;
    
    /**
     * 备注
     */
    private String remark;
}

