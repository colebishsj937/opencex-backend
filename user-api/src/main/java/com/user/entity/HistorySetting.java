package com.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 安全设置历史表实体类
 */
@Data
@TableName("history_setting")
public class HistorySetting {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Integer id;
    
    /**
     * uid
     */
    private Integer uid;
    
    /**
     * 操作IP
     */
    private String optIp;
    
    /**
     * 操作，1：手机号 2：邮箱 3：登录密码 4：谷歌验证码
     */
    private Integer optType;
    
    /**
     * 操作类型，1：开启 2：关闭 3：修改 4：找回
     */
    private Integer optStatus;
    
    /**
     * 登录系统，例如：Android,iOS,H5,Web
     */
    private String optSystem;
    
    /**
     * 创建时间
     */
    private LocalDateTime ctime;
}

