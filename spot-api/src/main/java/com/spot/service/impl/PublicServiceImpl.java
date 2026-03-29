package com.spot.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.alibaba.nacos.shaded.com.google.common.base.Splitter;
import com.spot.dto.*;
import com.spot.dto.LanguageConfDto;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.entity.ConfigSymbol;
import com.spot.entity.CurrencyCoin;
import com.spot.entity.LanguageConf;
import com.spot.resp.PublicResp;
import com.spot.service.ConfigCoinSymbolService;
import com.spot.service.ConfigSymbolService;
import com.spot.service.CurrencyCoinService;
import com.spot.service.LanguageConfService;
import com.spot.service.PublicService;
import com.spot.enums.LanguageConfStatusEnum;
import com.spot.enums.LanguageConfTypeEnum;
import com.spot.utils.ConfigKeyConstants;
import com.spot.utils.ConfigUtils;
import com.spot.utils.Constant;
import com.spot.utils.LocalCache;
import com.spot.utils.WebApiConstants;
import com.spot.resp.MarketResp;
import com.spot.service.PublicAppService;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.ui.ModelMap;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
public class PublicServiceImpl implements PublicService {

    // public_info 接口缓存，10分钟过期
    public static final Cache<String, PublicResp> PUBLIC_INFO = Caffeine.newBuilder()
            .expireAfterWrite(10, TimeUnit.MINUTES)
            .build();

    // public_info_market 接口缓存，10分钟过期
    public static final Cache<String, MarketResp> MARKET_INFO = Caffeine.newBuilder()
            .expireAfterWrite(10, TimeUnit.MINUTES)
            .build();

    @Autowired
    private ConfigCoinSymbolService configCoinSymbolService;

    @Autowired
    private PublicAppService publicAppService;

    @Autowired
    private ConfigSymbolService configSymbolService;

    @Autowired
    private LocalCache localCache;

    @Autowired
    private CurrencyCoinService currencyCoinService;

    @Autowired(required = false)
    private LanguageConfService languageConfService;

    @Override
    public PublicResp publicInfo(HttpServletRequest request, ModelMap modelMap) {
        // 生成缓存 key：exchangeClient + langKey
        String exchangeClient = request.getHeader("exchange-client");
        if (StringUtils.isEmpty(exchangeClient)) {
            exchangeClient = "web";
        }
        String langKey = getLangKey();
        String cacheKey = "public_info:" + exchangeClient + ":" + langKey;
        
        // 尝试从缓存获取
        PublicResp cachedResp = PUBLIC_INFO.getIfPresent(cacheKey);
        if (cachedResp != null) {
            return cachedResp;
        }
        
        PublicResp resp = new PublicResp();
        
        // coinList
        if (configCoinSymbolService != null) {
            try {
                List<ConfigCoinSymbol> coinSymbolList = configCoinSymbolService.getOpenCoinSymbols();
                if (coinSymbolList != null && !coinSymbolList.isEmpty()) {
                    Map<String, ShowNameSymbolDto> coinMap = new HashMap<>();
                    for (ConfigCoinSymbol coinSymbol : coinSymbolList) {
                        getCoinMap(coinSymbol, coinMap);
                    }
                    resp.setCoinList(coinMap);
                }
            } catch (Exception e) {
                log.warn("获取币种列表失败", e);
            }
        }
        // 汇率
        resp.setRate(getRateMap());
        
        // 市场索引
        String marketIndex = ConfigUtils.getStringByKey(ConfigKeyConstants.MARKET_INDEX);
        if (StringUtils.isNotBlank(marketIndex)) {
            resp.setMaket_index(marketIndex.toUpperCase());
        } else {
            resp.setMaket_index("USDT");
        }
        
        // 语言配置
        resp.setLan(getLanguage());
        
        // K线刻度
        String klineScale = ConfigUtils.getStringByKey(ConfigKeyConstants.KLINE_SCALE);
        List<String> klineNewScaleList = new ArrayList<>();
        if (StringUtils.isNotBlank(klineScale)) {
            klineNewScaleList = Splitter.on(",").trimResults().splitToList(klineScale);
        }
        resp.setKlineScale(klineNewScaleList);
        
        resp.setIsNewContract(0);
        resp.setContractOpen(0);
        resp.setFooter_style(0);
        resp.setMobileOpen(ConfigUtils.getStringByKey(ConfigKeyConstants.MOBILE_OPEN));
        
        // 语言列表
        List<LanguageConf> langList = new ArrayList<>();
        if (languageConfService != null) {
            try {
                // 通过 exchangeClient 从枚举中获取类型，如果获取不到则默认使用 APP
                LanguageConfTypeEnum typeEnum = LanguageConfTypeEnum.getByExchangeClient(exchangeClient);
                Integer type = typeEnum != null ? typeEnum.getValue() : LanguageConfTypeEnum.APP.getValue();
                Integer status = LanguageConfStatusEnum.OPEN.getValue();
                langList = languageConfService.selectByParms(type, status);
            } catch (Exception e) {
                log.warn("获取语言列表失败", e);
            }
        }
        resp.setLangList(new ArrayList<>(langList));
        
        // 市场信息
        resp.setMarket(getMarketMap());

        resp.setH5_mining_style(0);

        // 将结果存入缓存
        PUBLIC_INFO.put(cacheKey, resp);
        log.debug("public_info 结果已缓存，key: {}", cacheKey);

        return resp;
    }

    @Override
    public MarketResp publicInfoMarket(HttpServletRequest request, HttpServletResponse response) {
        try {
            // 设置连接保持活跃
            if (response != null) {
                response.setHeader("Connection", "keep-alive");
                response.setHeader("Keep-Alive", "timeout=30, max=1000");
            }

            // 生成缓存 key：exchangeClient + langKey
            String exchangeClient = request.getHeader("exchange-client");
            if (StringUtils.isEmpty(exchangeClient)) {
                exchangeClient = "web";
            }
            String langKey = getLangKey();
            String cacheKey = "public_info_market:" + exchangeClient + ":" + langKey;

            // 尝试从缓存获取
            MarketResp resp = MARKET_INFO.getIfPresent(cacheKey);
            if (resp != null && resp.getRate() != null && !resp.getRate().isEmpty()) {
                return resp;
            }

            resp = new MarketResp();

            // symbol Coin information 币对信息market
            Map<String, Map<String, ConfigSymbolDto>> marketMap = getMarketMap();
            resp.setMarket(marketMap);

            // Extract the rate and slave coin list 抽取rate和从币列表
            publicAppService.populateRateAndCoinList(resp, langKey);

            // Sorting symbol币对排序
            ArrayList<String> marketSort = new ArrayList<>();
            if (marketMap != null) {
                for (Map.Entry<String, Map<String, ConfigSymbolDto>> entry : marketMap.entrySet()) {
                    marketSort.add(entry.getKey());
                }
            }
            resp.setMarketSort(marketSort);

            // Synchronize with SaaS App 6.0 return values
            long now = System.currentTimeMillis();
            resp.setLocalPublicInfoTime(now);
            resp.setLocalPublicInfoTimeFormat(formatCurrentTime());

            MARKET_INFO.put(cacheKey, resp);

            return resp;
        } catch (Exception e) {
            log.error("public_info_market system error", e);
            throw new RuntimeException("public_info_market处理失败", e);
        }
    }

    /**
     * 格式化当前时间
     * @return 格式化后的时间字符串
     */
    private String formatCurrentTime() {
        LocalDateTime now = LocalDateTime.now();
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        return now.format(formatter);
    }

    private void getCoinMap(ConfigCoinSymbol coinSymbol, Map<String, ShowNameSymbolDto> coinMap) {
        ShowNameSymbolDto dto = new ShowNameSymbolDto();
        dto.setSort(coinSymbol.getSort());
        dto.setName(coinSymbol.getCoinSymbol() != null ? coinSymbol.getCoinSymbol().toUpperCase() : "");
        dto.setShowPrecision(coinSymbol.getShowPrecision());
        dto.setIcon(coinSymbol.getIcon());
        dto.setContractPrecision(coinSymbol.getContractPrecision());
        // 币种别名
        String showName = coinSymbol.getCoinSymbol() != null ? coinSymbol.getCoinSymbol().toUpperCase() : "";
        dto.setShowName(showName);
        dto.setDepositOpen("0");
        coinMap.put(coinSymbol.getCoinSymbol() != null ? coinSymbol.getCoinSymbol().toUpperCase() : "", dto);
    }

    private HashMap<String, Object> getRateMap() {
        // 1. 先读内存缓存（20分钟）
        String rateMapJson = Constant.RATE_MAP_CACHE.getIfPresent(Constant.RATE_MAP_KEY);
        if (StringUtils.isNotBlank(rateMapJson)) {
            try {
                return JSON.parseObject(rateMapJson, HashMap.class);
            } catch (Exception e) {
                log.warn("解析缓存中的汇率映射数据失败，重新计算: {}", e.getMessage());
            }
        }

        HashMap<String, Object> rateMap = new HashMap<>();

        // 获取币种对USDT的市场价格
        Map<String, BigDecimal> localQEPrice = null;
        if (localCache != null) {
            localQEPrice = localCache.getLocalQEPrice();
        }
        if (localQEPrice == null || localQEPrice.isEmpty()) {
            return rateMap;
        }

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
        List<CurrencyCoin> allCurrencyCoin = null;
        if (currencyCoinService != null) {
            allCurrencyCoin = currencyCoinService.getAllCurrencyCoin();
        }
        if (allCurrencyCoin == null || allCurrencyCoin.isEmpty()) {
            // 将计算结果存入缓存
            if (!rateMap.isEmpty()) {
                try {
                    Constant.RATE_MAP_CACHE.put(Constant.RATE_MAP_KEY, JSON.toJSONString(rateMap));
                } catch (Exception e) {
                    log.warn("保存汇率映射数据到缓存失败: {}", e.getMessage());
                }
            }
            return rateMap;
        }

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

        // 将计算结果存入缓存
        if (!rateMap.isEmpty()) {
            try {
                Constant.RATE_MAP_CACHE.put(Constant.RATE_MAP_KEY, JSON.toJSONString(rateMap));
            } catch (Exception e) {
                log.warn("保存汇率映射数据到缓存失败: {}", e.getMessage());
            }
        }

        return rateMap;
    }

    private LanDto getLanguage() {
        LanDto lanDto = new LanDto();
        
        // 获取默认语言
        String defaultLang = ConfigUtils.getStringByKey(ConfigKeyConstants.EXCHANGE_DEFAULT_LANGUAGE);
        if (StringUtils.isBlank(defaultLang)) {
            defaultLang = WebApiConstants.SYSTEM_DEFAULT_LANGUAGE;
        }
        lanDto.setDefLan(defaultLang);
        
        // 获取语言列表
        List<LanguageConfDto> resultLangList = new ArrayList<>();
        if (languageConfService != null) {
            try {
                // 通过 exchangeClient 从枚举中获取类型，如果获取不到则默认使用 APP
                // 注意：getLanguage 方法中没有 exchangeClient 参数，这里默认使用 APP
                LanguageConfTypeEnum typeEnum = LanguageConfTypeEnum.APP;
                Integer type = typeEnum.getValue();
                Integer status = LanguageConfStatusEnum.OPEN.getValue();
                List<LanguageConf> languageConfList = languageConfService.selectByParms(type, status);
                
                for (LanguageConf languageConf : languageConfList) {
                    LanguageConfDto dto = new LanguageConfDto();
                    dto.setId(languageConf.getLangKey());
                    dto.setName(languageConf.getLangName());
                    resultLangList.add(dto);
                }
            } catch (Exception e) {
                log.warn("获取语言配置列表失败", e);
            }
        }
        lanDto.setLanList(resultLangList);
        
        return lanDto;
    }

    private Map<String, Map<String, ConfigSymbolDto>> getMarketMap() {
        Map<String, Map<String, ConfigSymbolDto>> market = new HashMap<>();
        if (configSymbolService != null) {
            try {
                List<ConfigSymbol> openSymbolList = configSymbolService.getOpenSymbols();
                if (openSymbolList != null) {
                    openSymbolList.sort(Comparator.comparing(ConfigSymbol::getSort));
                    Map<String, ConfigSymbolDto> map = new HashMap<>();
                    for (ConfigSymbol tempSymbol : openSymbolList) {
                        ConfigSymbolDto dto = new ConfigSymbolDto();
                        dto.setLimitVolumeMin(tempSymbol.getLimitVolumeMin());
                        dto.setLimitPriceMin(tempSymbol.getLimitPriceMin());
                        dto.setSymbol(tempSymbol.getSymbol());
                        dto.setShowName(tempSymbol.getBase() != null && tempSymbol.getQuote() != null ? 
                                tempSymbol.getBase().toUpperCase() + "/" + tempSymbol.getQuote().toUpperCase() : "");
                        dto.setMarketBuyMin(tempSymbol.getMarketBuyMin());
                        dto.setMultiple(0);
                        dto.setIsOnlyHoldShow((byte) 0);
                        dto.setMarketSellMin(tempSymbol.getMarketSellMin());
                        dto.setSort(tempSymbol.getSort());
                        dto.setVolume(tempSymbol.getVolumePre());
                        dto.setDepth(getSymbolDepthSelect(tempSymbol.getSymbol()));
                        dto.setPrice(tempSymbol.getPricePre());
                        dto.setIsMine("0");
                        dto.setIsLimitPlat("0");
                        dto.setName(tempSymbol.getBase() != null && tempSymbol.getQuote() != null ? 
                                tempSymbol.getBase().toUpperCase() + "/" + tempSymbol.getQuote().toUpperCase() : "");
                        dto.setShowPrecision(tempSymbol.getPricePre());
                        dto.setLongName(tempSymbol.getBase());
                        map.put(dto.getShowName(), dto);
                        if (tempSymbol.getQuote() != null) {
                            market.put(tempSymbol.getQuote().toUpperCase(), map);
                        }
                    }
                }
            } catch (Exception e) {
                log.warn("获取市场信息失败", e);
            }
        }
        return market;
    }

    private List<String> getMarketKey(Map<String, Map<String, ConfigSymbolDto>> map) {
        List<String> list = new ArrayList<>();
        if (map != null && !map.isEmpty()) {
            for (Map.Entry<String, Map<String, ConfigSymbolDto>> entry : map.entrySet()) {
                list.add(entry.getKey());
            }
        }
        return list;
    }

    private String getSymbolDepthSelect(String symbol) {
        String result = "";
        if (configSymbolService != null) {
            try {
                ConfigSymbol configSymbol = configSymbolService.getConfigSymbol(symbol);
                if (configSymbol != null) {
                    BigDecimal depth0 = new BigDecimal("0.00000001");
                    BigDecimal depth1 = new BigDecimal("0.000001");
                    BigDecimal depth2 = new BigDecimal("0.0001");
                    
                    // TODO: isFiat 字段在实体类中不存在，默认使用非法币逻辑
                    if (configSymbol.getDepth0Pre() != null) {
                        depth0 = new BigDecimal("1").movePointLeft(configSymbol.getDepth0Pre().intValue());
                    }
                    if (configSymbol.getDepth1Pre() != null) {
                        depth1 = new BigDecimal("1").movePointLeft(configSymbol.getDepth1Pre().intValue());
                    }
                    if (configSymbol.getDepth2Pre() != null) {
                        depth2 = new BigDecimal("1").movePointLeft(configSymbol.getDepth2Pre().intValue());
                    }
                    
                    if (depth0.toPlainString().equalsIgnoreCase("1")) {
                        result = depth0.toPlainString();
                    } else if (depth1.toPlainString().equalsIgnoreCase("1")) {
                        result = depth0.toPlainString() + "," + depth1.toPlainString();
                    } else {
                        result = depth0.toPlainString() + "," + depth1.toPlainString() + "," + depth2.toPlainString();
                    }
                }
            } catch (Exception e) {
                log.warn("获取币对深度失败", e);
            }
        }
        return result;
    }

    private String getLangKey() {
        // TODO: 从请求头或用户信息中获取语言key
        return "en";
    }

    private String getNcLang(String langKey) {
        // TODO: 根据langKey获取NC语言
        return langKey;
    }

    private Map<String, String> getEmailOptCode() {
        // TODO: 实现Email操作码获取逻辑
        return new HashMap<>();
    }

    private Map<String, String> getSmsOptCode() {
        // TODO: 实现SMS操作码获取逻辑
        return new HashMap<>();
    }
}
