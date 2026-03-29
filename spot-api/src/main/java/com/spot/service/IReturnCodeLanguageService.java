package com.spot.service;

import java.util.Map;

/**
 * 返回编码多语言服务接口
 */
public interface IReturnCodeLanguageService {

    /**
     * 根据编码和语言获取消息内容
     *
     * @param code     编码
     * @param language 语言（如：zh_CN, en_US等）
     * @return 消息内容，如果不存在则返回null
     */
    String getMessage(String code, String language);

    /**
     * 加载所有多语言数据到内存
     */
    void loadAllToCache();

    /**
     * 获取所有多语言数据
     *
     * @return code -> language -> message 的映射
     */
    Map<String, Map<String, String>> getAllMessages();

    /**
     * 从数据库查询指定编码的多语言消息并更新缓存
     *
     * @param code 编码
     * @param language 语言（如：zh_CN, en_US等）
     * @return 消息内容，如果不存在则返回null
     */
    String getMessageFromDatabaseAndCache(String code, String language);
}
