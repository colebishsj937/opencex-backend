package com.spot.service;

import com.spot.resp.MarketResp;

/**
 * APP首页公共数据接口，核心包括基础信息和币对信息
 */
public interface PublicAppService {

    /**
     * 填充汇率和币种列表
     * @param resp 响应对象
     * @param langType 语言类型
     */
    void populateRateAndCoinList(MarketResp resp, String langType);
}
