package com.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 用户属性表实体类
 */
@Data
@TableName("user_ext")
public class UserExt {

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
     * 邀请码
     */
    private String inviteCode;
    
    /**
     * 被邀请码
     */
    private String invitedCode;
    
    /**
     * 创建时间
     */
    private LocalDateTime ctime;
    
    /**
     * 修改时间
     */
    private LocalDateTime mtime;
    
    /**
     * 使用平台币作为交易手续费的开关，0使用，1停用
     */
    private Integer useFeeCoinOpen;
    
    /**
     * 平台币作为手续费时费率
     */
    private BigDecimal feeCoinRate;
    
    /**
     * 用户页面语言环境
     */
    private String language;
    
    /**
     * 通知消息设置
     */
    private String notifyTypes;
    
    /**
     * 涨跌色：1=绿涨|跌红 2=红涨|绿跌
     */
    private Integer riseFallColor;
    
    /**
     * 用户通知语言
     */
    private String langKey;
}

