package com.user.entity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 发送邮件请求 DTO
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendEmailReq {
    /**
     * 来自
     */
    private String from;

    /**
     * 发送用户列表
     */
    private String to;

    /**
     * email主题
     */
    private String subject;

    /**
     * email内容
     */
    private String content;

    /**
     * 重试次数
     * 默认为 0
     */
    private Integer retry = 0;

    /**
     * 多语言环境
     */
    private String lang = "zh_CN";
}

