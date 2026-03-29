package com.spot.service.impl;

import com.alibaba.fastjson.JSON;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.entity.CurrencyCoin;
import com.spot.resp.MarketResp;
import com.spot.service.ConfigCoinSymbolService;
import com.spot.service.CurrencyCoinService;
import com.spot.service.PublicAppService;
import com.spot.utils.ConfigUtils;
import com.spot.utils.Constant;
import com.spot.utils.LocalCache;
import com.spot.utils.WebApiConstants;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class PublicAppServiceImpl implements PublicAppService {

    @Autowired
    private ConfigCoinSymbolService configCoinSymbolService;

    @Autowired
    private LocalCache localCache;

    @Autowired
    private CurrencyCoinService currencyCoinService;

    /**
     * 填充汇率和币种列表
     * @param resp 响应对象
     * @param langType 语言类型
     */
    @Override
    public void populateRateAndCoinList(MarketResp resp, String langType) {
        // 汇率 rate
        HashMap<String, Object> rateMap = new HashMap<>();

        // 1. 先读内存缓存（20分钟）
        String rateMapJson = Constant.RATE_MAP_CACHE.getIfPresent(Constant.RATE_MAP_KEY);
        boolean cacheHit = false;
        if (StringUtils.isNotBlank(rateMapJson)) {
            try {
                rateMap = JSON.parseObject(rateMapJson, HashMap.class);
                if (rateMap != null && !rateMap.isEmpty()) {
                    cacheHit = true;
                }
            } catch (Exception e) {
                log.warn("解析缓存中的汇率映射数据失败，重新计算: {}", e.getMessage());
            }
        }

        // 2. 如果缓存未命中或解析失败，重新计算
        if (!cacheHit) {
            // 获取币种对USDT的市场价格
            Map<String, BigDecimal> localQEPrice = localCache.getLocalQEPrice();
            if (localQEPrice == null || localQEPrice.isEmpty()) {
                resp.setRate(new HashMap<>());
            } else {
                // 添加USDT本身的汇率（USDT/USDT = 1）
                Map<String, Object> usdtRateMap = new HashMap<>();
                usdtRateMap.put("symbol", "$");  // USDT使用$符号
                Map<String, BigDecimal> usdtCoinPriceMap = new HashMap<>();
                // USDT对USDT的汇率是1
                usdtCoinPriceMap.put("USDT", BigDecimal.ONE);
                // 添加其他币种对USDT的价格
                for (Map.Entry<String, BigDecimal> entry : localQEPrice.entrySet()) {
                    String coinSymbol = entry.getKey();
                    BigDecimal coinToUsdtPrice = entry.getValue();
                    if (coinSymbol != null && coinToUsdtPrice != null) {
                        usdtCoinPriceMap.put(coinSymbol.toUpperCase(), coinToUsdtPrice);
                    }
                }
                usdtRateMap.put("rates", usdtCoinPriceMap);
                rateMap.put("USDT", usdtRateMap);

                // 获取USDT对法币的汇率
                List<CurrencyCoin> allCurrencyCoin = currencyCoinService.getAllCurrencyCoin();
                if (allCurrencyCoin != null && !allCurrencyCoin.isEmpty()) {
                    // 遍历每个法币，计算该法币对各个币种的汇率
                    for (CurrencyCoin currencyCoin : allCurrencyCoin) {
                        String currency = currencyCoin.getCurrency();
                        BigDecimal usdtToCurrencyRate = currencyCoin.getRate();
                        String currencySymbol = currencyCoin.getSymbol();
                        Integer coinPrecision = currencyCoin.getCoinPrecision();

                        if (currency == null || usdtToCurrencyRate == null) {
                            continue;
                        }

                        // 构建法币汇率Map，包含法币符号和汇率数据
                        Map<String, Object> currencyRateMap = new HashMap<>();
                        currencyRateMap.put("symbol", currencySymbol != null ? currencySymbol : "");  // 法币符号
                        currencyRateMap.put("coin_precision", coinPrecision != null ? coinPrecision : null);  // 币种精度
                        currencyRateMap.put("coin_fiat_precision", coinPrecision != null ? coinPrecision : null);  // 法币精度

                        // 计算该法币对各个币种的价格
                        Map<String, BigDecimal> coinPriceMap = new HashMap<>();
                        // USDT对该法币的汇率
                        coinPriceMap.put("USDT", usdtToCurrencyRate);
                        // 其他币种对该法币的价格
                        for (Map.Entry<String, BigDecimal> entry : localQEPrice.entrySet()) {
                            String coinSymbol = entry.getKey();
                            BigDecimal coinToUsdtPrice = entry.getValue();

                            if (coinSymbol != null && coinToUsdtPrice != null) {
                                // 币种对法币的价格 = 币种对USDT的价格 × USDT对法币的汇率
                                BigDecimal coinToCurrencyPrice = coinToUsdtPrice.multiply(usdtToCurrencyRate);
                                coinPriceMap.put(coinSymbol.toUpperCase(), coinToCurrencyPrice);
                            }
                        }

                        currencyRateMap.put("rates", coinPriceMap);
                        rateMap.put(currency.toUpperCase(), currencyRateMap);
                    }
                }

                // 3. 将计算结果存入缓存
                if (!rateMap.isEmpty()) {
                    try {
                        Constant.RATE_MAP_CACHE.put(Constant.RATE_MAP_KEY, JSON.toJSONString(rateMap));
                    } catch (Exception e) {
                        log.warn("保存汇率映射数据到缓存失败: {}", e.getMessage());
                    }
                }

                resp.setRate(rateMap);
            }
        } else {
            // 缓存命中，直接使用缓存的rateMap
            resp.setRate(rateMap);
        }

        // 币种信息
        List<ConfigCoinSymbol> coinSymbolList = configCoinSymbolService.getAllIsOpen();
        if (coinSymbolList == null || coinSymbolList.isEmpty()) {
            resp.setCoinList(new LinkedHashMap<>());
        } else {
            LinkedHashMap<String, Object> coinMapData = new LinkedHashMap<>();
            for (ConfigCoinSymbol coinSymbol : coinSymbolList) {
                if (coinSymbol != null && coinSymbol.getMainChainType() != null && coinSymbol.getMainChainType() != 2) {
                    HashMap<String, Object> coinMap = new HashMap<>(16);
                    coinMap.put("sort", coinSymbol.getSort());
                    coinMap.put("name", coinSymbol.getCoinSymbol() != null ? coinSymbol.getCoinSymbol().toUpperCase() : "");
                    
                    // 币种标签
                    String coinTag = StringUtils.isNotBlank(coinSymbol.getCoinTag()) ? coinSymbol.getCoinTag() : "";
                    coinMap.put("coinTag", coinTag);

                    String showName = coinSymbol.getName();
                    coinMap.put("showName", StringUtils.isNotBlank(showName) ? showName : 
                            (coinSymbol.getCoinSymbol() != null ? coinSymbol.getCoinSymbol().toUpperCase() : ""));

                    coinMap.put("showPrecision", coinSymbol.getShowPrecision());
                    coinMap.put("contractPrecision", coinSymbol.getContractPrecision());
                    coinMap.put("tokenBase", coinSymbol.getTokenBase());
                    coinMap.put("icon", coinSymbol.getIcon());
                    coinMap.put("otcOpen", coinSymbol.getOtcOpen());
                    coinMap.put("tagType", coinSymbol.getTagType() != null ? coinSymbol.getTagType() : 0);

                    if (coinSymbol.getCoinSymbol() != null) {
                        coinMapData.put(coinSymbol.getCoinSymbol().toUpperCase(), coinMap);
                    }
                }
            }
            resp.setCoinList(coinMapData);
        }
        
        // 从币币种列表
        resp.setFollowCoinList(new LinkedHashMap<>());
    }
}
