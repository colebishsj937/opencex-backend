package com.spot.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.spot.mapper.ConfigSymbolMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 币种精度配置服务
 * 缓存和管理币种的深度精度配置
 * 对应Go: SymbolPrecisionMap
 * 
 * @author system
 * @date 2026-01-29
 */
@Service
public class SymbolPrecisionService {
    
    private static final Logger log = LoggerFactory.getLogger(SymbolPrecisionService.class);
    
    private final ConfigSymbolMapper configSymbolMapper;
    
    /**
     * 精度配置缓存
     * key: symbol (小写)
     * value: [depth0_pre, depth1_pre, depth2_pre]
     * 
     * 对应Go: var SymbolPrecisionMap = make(map[string][]int)
     */
    private final Map<String, int[]> symbolPrecisionMap = new ConcurrentHashMap<>();
    
    public SymbolPrecisionService(ConfigSymbolMapper configSymbolMapper) {
        this.configSymbolMapper = configSymbolMapper;
    }
    
    /**
     * 初始化时加载精度配置
     */
    @PostConstruct
    public void init() {
        log.info("初始化币种精度配置...");
        loadPrecisionConfig();
    }
    
    /**
     * 定时刷新精度配置（每60分钟）
     * 对应Go: refreshPrecisionData() - 每60分钟
     */
    @Scheduled(fixedRate = 60 * 60 * 1000)
    public void refreshPrecisionConfig() {
        log.info("定时刷新币种精度配置...");
        loadPrecisionConfig();
    }
    
    /**
     * 从数据库加载精度配置
     * 对应Go: CacheAllPrecision()
     */
    @DS("master")
    private void loadPrecisionConfig() {
        try {
            // 查询所有开启的币种配置
            List<Map<String, Object>> symbols = configSymbolMapper.selectOpenSymbolsPrecision();
            
            if (symbols == null || symbols.isEmpty()) {
                log.warn("未查询到币种精度配置");
                return;
            }
            
            // 清空旧配置
            symbolPrecisionMap.clear();
            
            // 加载新配置
            for (Map<String, Object> symbol : symbols) {
                String symbolName = ((String) symbol.get("symbol")).toLowerCase();
                Integer depth0 = (Integer) symbol.get("depth0_pre");
                Integer depth1 = (Integer) symbol.get("depth1_pre");
                Integer depth2 = (Integer) symbol.get("depth2_pre");
                
                // 默认值处理
                if (depth0 == null) depth0 = 2;
                if (depth1 == null) depth1 = 4;
                if (depth2 == null) depth2 = 6;
                
                symbolPrecisionMap.put(symbolName, new int[]{depth0, depth1, depth2});
            }
            
            log.info("币种精度配置加载完成，共{}个币种", symbolPrecisionMap.size());
            
        } catch (Exception e) {
            log.error("加载币种精度配置失败", e);
        }
    }
    
    /**
     * 获取指定币种和step的精度
     * 
     * @param symbol 币种（小写）
     * @param step step档位 (0, 1, 2)
     * @return 精度值，如果不存在返回null
     */
    public Integer getPrecision(String symbol, int step) {
        int[] precisions = symbolPrecisionMap.get(symbol.toLowerCase());
        if (precisions == null || step < 0 || step >= precisions.length) {
            return null;
        }
        return precisions[step];
    }
    
    /**
     * 检查币种是否存在精度配置
     * 
     * @param symbol 币种（小写）
     * @return 是否存在
     */
    public boolean hasPrecision(String symbol) {
        return symbolPrecisionMap.containsKey(symbol.toLowerCase());
    }
    
    /**
     * 获取所有配置的币种
     * 
     * @return 币种列表
     */
    public java.util.Set<String> getAllSymbols() {
        return symbolPrecisionMap.keySet();
    }
    
    /**
     * 手动刷新配置
     */
    public void refresh() {
        loadPrecisionConfig();
    }
}

