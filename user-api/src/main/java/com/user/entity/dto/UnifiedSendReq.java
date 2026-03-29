package com.user.entity.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 统一发送请求（邮件和系统消息）
 * 调用方只需传入业务类别和触发事件，系统根据模板表配置自动判断发送邮件或系统消息
 *
 * @author system
 */
@Data
public class UnifiedSendReq {

    /**
     * 业务类别（必填）
     * 2 表示账户与安全相关的业务
     */
    private String category;

    /**
     * 触发事件（必填）
     * 1 : 注册成功欢迎信
     * 2 : 登录/注册邮箱验证
     * 3 : 二次验证(2FA)启用/关闭/重置
     * 4 : 新设备登录尝试/成功
     * 5 : 密码修改成功
     * 6 : 账户被锁定/冻结
     * 7 : 安全提醒/风险提示
     */
    private String triggerCondition;

    /**
     * 用户ID列表（系统消息发送时使用）
     */
    private List<String> uids;

    /**
     * 邮箱地址列表（邮件发送时使用）
     */
    private List<String> emails;

    /**
     * 模板参数（可选）
     * 用于替换模板中的占位符，如 {{userName}}、{{code}} 等
     */
    private Map<String, Object> paramMap;

    /**
     * 多语言环境（可选，默认 zh_CN）
     */
    private String lang = "zh_CN";

    /**
     * 重试次数（可选，默认 0）
     */
    private Integer retry = 0;

    /**
     * 是否直接发送（可选，默认 false）
     */
    private Boolean direct = false;
}

