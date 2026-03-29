package com.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 经纪人信息表实体类
 */
@Data
@TableName("agent_user")
public class AgentUser {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Integer id;
    
    /**
     * 用户Id
     */
    private Integer uid;
    
    /**
     * 邀请人uid
     */
    private Integer pid;
    
    /**
     * 邀请码
     */
    private String inviteCode;
    
    /**
     * 经纪人来源 0.系统设置 1.受邀请 2.默认角色注册
     */
    private Integer type;
    
    /**
     * 生效状态 0:失效, 1:生效
     */
    private Integer auditStatus;
    
    /**
     * 创建时间
     */
    private LocalDateTime ctime;
    
    /**
     * 修改时间
     */
    private LocalDateTime mtime;
    
    /**
     * 审核时间
     */
    private LocalDateTime auditTime;
    
    /**
     * type 生效日期
     */
    private LocalDate takeDate;
    
    /**
     * 父级目录
     */
    private String uidPath;
    
    /**
     * 等级
     */
    private Integer level;
    
    /**
     * 商户id，0表示SAAS总平台
     */
    private Integer companyId;
    
    /**
     * 角色id
     */
    private Integer roleId;
    
    /**
     * 角色名称
     */
    private String roleName;
    
    /**
     * 下属经纪人角色id
     */
    private Integer childRoleId;
    
    /**
     * 下属经纪人角色名称
     */
    private String childRoleName;
    
    /**
     * 用户状态 0.无效 1.有效
     */
    private Integer status;
    
    /**
     * 返佣比例
     */
    private BigDecimal rebateRate;
    
    /**
     * 现货返佣比例
     */
    private BigDecimal spotRebateRate;
}


