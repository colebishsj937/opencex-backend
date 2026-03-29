package com.user.service;

import java.util.Map;

public interface SendMessageService {
    void sendMessageAsync(String typeValue, String triggerValue, Map<String, Object> paramMap, String uid, String email, String lang);
}

