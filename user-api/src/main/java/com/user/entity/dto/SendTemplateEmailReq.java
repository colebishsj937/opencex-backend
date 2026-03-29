package com.user.entity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

/**
 * 发送模板邮件请求 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendTemplateEmailReq {
    /**
     * 邮件类型
     * 1 : 验证码
     * 2 : 系统通知
     * 3 : 营销活动
     * 4 : 风险提示
     */
    private String emailType;

    /**
     * 邮件触发事件
     * 1 : 注册
     * 2 : 登录
     */
    private String triggerCondition;

    /**
     * 发送用户列表（邮箱地址）
     */
    private List<String> users;

    /**
     * 用户ID列表（用于记录日志）
     */
    private List<String> userIds;

    /**
     * 不同消息的不同参数
     */
    private Map<String, Object> paramMap;

    /**
     * 重试次数
     * 默认为 0
     */
    private Integer retry = 0;

    /**
     * 直接发送
     */
    private Boolean direct = false;

    /**
     * 多语言环境
     */
    private String lang = "zh_CN";
}

