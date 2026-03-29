package com.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 用户表实体类
 */
@Data
@TableName("user")
public class User {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Integer id;
    
    /**
     * 手机号对应的国家编码
     */
    private String countryCode;
    
    /**
     * 手机号码
     */
    private String mobileNumber;
    
    /**
     * 邮箱
     */
    private String email;
    
    /**
     * 登录密码
     */
    private String loginPword;
    
    /**
     * 资金密码
     */
    private String capitalPword;
    
    /**
     * 昵称
     */
    private String nickname;
    
    /**
     * 个人签名
     */
    private String signatureInfo;
    
    /**
     * 个人标识
     */
    private String logoInfo;
    
    /**
     * 头像
     */
    private String pictureUrl;
    
    /**
     * 用户登录冻结状态：0冻结，1：正常
     */
    private Integer loginStatus;
    
    /**
     * 登陆冻结到期时间
     */
    private LocalDateTime loginexpireTime;
    
    /**
     * 用户交易冻结状态：0冻结，1：正常
     */
    private Integer excStatus;
    
    /**
     * 交易冻结时间
     */
    private LocalDateTime excexpireTime;
    
    /**
     * 用户提现冻结状态：0冻结，1：正常
     */
    private Integer withdrawStatus;
    
    /**
     * 提现冻结到期时间
     */
    private LocalDateTime withdrawexpireTime;
    
    /**
     * 创建时间
     */
    private LocalDateTime ctime;
    
    /**
     * 修改时间
     */
    private LocalDateTime mtime;
    
    /**
     * 是否开启了谷歌认证:0-未开启,1-开启
     */
    private Integer googleAuthenticatorStatus;
    
    /**
     * 谷歌认证key值
     */
    private String googleAuthenticatorKey;
    
    /**
     * 是否开启了手机认证:0-未开启,1-开启
     */
    private Integer mobileAuthenticatorStatus;
    
    /**
     * 用户注销状态：0正常，1：已注销
     */
    private Integer status;
}

