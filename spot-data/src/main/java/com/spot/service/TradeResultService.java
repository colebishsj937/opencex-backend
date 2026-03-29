package com.spot.service;

import com.spot.dto.mq.TradeResult;

/**
 * 交易结果处理服务接口
 */
public interface TradeResultService {

    /**
     * 处理成交结果
     * @param tradeResult 交易结果
     */
    void processTradeResult(TradeResult tradeResult);

    /**
     * 处理撤单结果
     * @param tradeResult 交易结果
     */
    void processCancelResult(TradeResult tradeResult);

    /**
     * 处理挂单结果
     * @param tradeResult 交易结果
     */
    void processPendingOrder(TradeResult tradeResult);
}
