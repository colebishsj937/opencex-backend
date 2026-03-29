package com.user.service.impl;

import com.user.entity.dto.UnifiedSendReq;
import com.user.feign.CmsUnifiedSendClient;
import com.user.service.SendMessageService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
public class SendMessageServiceImpl implements SendMessageService {

    @Autowired
    private CmsUnifiedSendClient cmsUnifiedSendClient;

    @Async
    @Override
    public void sendMessageAsync(String type, String trigger, Map<String, Object> paramMap, String uid, String email, String lang) {
        List<String> emails = new ArrayList<>();
        emails.add(email);
        
        try {
            log.info("=====发送消息开始,type:{},trigger:{},paramMap:{},lang:{}", type, trigger, paramMap, lang);
            
            // 使用统一发送接口
            UnifiedSendReq unifiedSendReq = new UnifiedSendReq();
            unifiedSendReq.setCategory(type); // 消息分类
            unifiedSendReq.setTriggerCondition(trigger); // 触发条件
            unifiedSendReq.setEmails(emails);
            unifiedSendReq.setParamMap(paramMap);
            unifiedSendReq.setLang(StringUtils.isNotBlank(lang) ? lang : "zh_CN");
            unifiedSendReq.setDirect(false);
            unifiedSendReq.setRetry(0);
            
            cmsUnifiedSendClient.send(unifiedSendReq);
            log.info("发送消息成功: type={}, trigger={}, email={}", type, trigger, email);
        } catch (Exception e) {
            log.error("发送消息异常: type={}, trigger={}, email={}, error={}", type, trigger, email, e.getMessage(), e);
        }
    }
}

