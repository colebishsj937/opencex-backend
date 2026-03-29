package com.spot.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 统一发送请求（邮件和系统消息）
 */
@Data
public class UnifiedSendReq {
    private String category;
    private String triggerCondition;
    private List<String> uids;
    private List<String> emails;
    private Map<String, Object> paramMap;
    private String lang = "zh_CN";
    private Integer retry = 0;
    private Boolean direct = false;
}


