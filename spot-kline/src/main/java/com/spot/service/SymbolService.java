package com.spot.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.spot.entity.ConfigSymbol;
import com.spot.mapper.ConfigSymbolMapper;
import com.spot.mapper.KlineMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 币种配置服务（使用MyBatis）
 * 
 * @author system
 * @date 2026-01-28
 */
@Service
public class SymbolService {
    
    private static final Logger log = LoggerFactory.getLogger(SymbolService.class);
    
    private final ConfigSymbolMapper configSymbolMapper;
    private final KlineMapper klineMapper;
    
    public SymbolService(ConfigSymbolMapper configSymbolMapper, KlineMapper klineMapper) {
        this.configSymbolMapper = configSymbolMapper;
        this.klineMapper = klineMapper;
    }
    
    /**
     * 获取所有开启的交易对
     * 使用master数据源（spot库）
     */
    @DS("master")
    public List<String> getAllActiveSymbols() {
        try {
            List<ConfigSymbol> symbols = configSymbolMapper.selectActiveSymbols();
            return symbols.stream()
                    .map(symbol -> symbol.getSymbol().toLowerCase())
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("获取交易对列表失败", e);
            return List.of();
        }
    }
    
    /**
     * 确保K线表存在
     * 使用kline数据源（spot_kline库）
     */
    @DS("kline")
    public void ensureKlineTableExists(String symbol) {
       // TODO: 实现确保K线表存在
       // 联系作者tg: @maotouying_cc
    }
    
    /**
     * 根据symbol查询配置
     * 使用master数据源（spot库）
     */
    @DS("master")
    public ConfigSymbol getSymbolConfig(String symbol) {
        try {
            return configSymbolMapper.selectBySymbol(symbol);
        } catch (Exception e) {
            log.error("查询交易对配置失败: symbol={}", symbol, e);
            return null;
        }
    }
}

