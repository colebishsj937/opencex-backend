package com.user.feign;

import com.user.entity.dto.UnifiedSendReq;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

/**
 * CMS统一发送服务Feign客户端
 */
@FeignClient(name = "cms", path = "/api/unified-send")
public interface CmsUnifiedSendClient {

    /**
     * 统一发送接口（邮件和系统消息）
     * 根据配置的模板表自动判断发送邮件或系统消息
     *
     * @param unifiedSendReq 统一发送请求
     * @return 发送结果
     */
    @PostMapping("/send")
    Object send(@RequestBody UnifiedSendReq unifiedSendReq);
}

