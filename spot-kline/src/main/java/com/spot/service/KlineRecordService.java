package com.spot.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.spot.constant.KlineConstants;
import com.spot.entity.Kline;
import com.spot.mapper.KlineMapper;
import com.spot.model.binance.KlineMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

/**
 * K线数据记录服务（使用MyBatis）
 * 负责将K线数据保存到数据库
 * 
 * @author system
 * @date 2026-01-28
 */
@Service
public class KlineRecordService {
    
    private static final Logger log = LoggerFactory.getLogger(KlineRecordService.class);
    
    private final KlineMapper klineMapper;
    
    public KlineRecordService(KlineMapper klineMapper) {
        this.klineMapper = klineMapper;
    }
    
    /**
     * 保存K线数据到数据库
     * 使用kline数据源（spot_kline库）
     *
     * @param symbol 交易对（如：btcusdt）
     * @param klineMsg 币安K线消息
     */
    @DS("kline")
    public void saveKlineData(String symbol, KlineMessage.Kline klineMsg) {
        log.error("╔════════════════════════════════════════════════════════╗");
        log.error("║  K线数据库存储功能已禁用                              ║");
        log.error("║  联系作者获取完整实现: @maotouying_cc (Telegram)       ║");
        log.error("╚════════════════════════════════════════════════════════╝");
    }
}

