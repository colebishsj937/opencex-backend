package com.spot.utils;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.service.ConfigCoinSymbolService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Component
@Slf4j
public class LocalCache {

    public static final ConcurrentHashMap<String, BigDecimal> SYMBOL_QEPRICE_CACHE = new ConcurrentHashMap<>();
    
    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private ConfigCoinSymbolService configCoinSymbolService;

    @Scheduled(initialDelay = 100, fixedRate = 60 * 1000)
    public void loadOpenCoinSymbols() {
        load();
    }

    private void load() {
        try {
            List<ConfigCoinSymbol> openCoinSymbolList = configCoinSymbolService.getOpenCoinSymbols();
            if (openCoinSymbolList == null || openCoinSymbolList.isEmpty()) {
                return;
            }

            // 从Redis批量获取价格
            List<String> coinSymbols = openCoinSymbolList.stream()
                    .map(ConfigCoinSymbol::getCoinSymbol)
                    .filter(symbol -> symbol != null && !"USDT".equals(symbol)) // USDT固定为1，不需要从Redis获取
                    .collect(Collectors.toList());

            if (!coinSymbols.isEmpty()) {
                // 构建交易对符号列表（添加USDT后缀）
                List<String> symbols = coinSymbols.stream()
                        .map(symbol -> symbol + "USDT")
                        .collect(Collectors.toList());

                // 从Redis批量获取价格
                Map<String, BigDecimal> redisPriceMap = batchGetLatestPrices(symbols);

                // 更新缓存
                for (String coinSymbol : coinSymbols) {
                    String symbol = coinSymbol + "USDT";
                    BigDecimal price = redisPriceMap.get(symbol);

                    if (price != null) {
                        SYMBOL_QEPRICE_CACHE.put(coinSymbol, price);
                    }
                }
            }

            // USDT固定为1
            SYMBOL_QEPRICE_CACHE.put("USDT", BigDecimal.ONE);

        } catch (Exception e) {
            log.error("update QuickExchangePrice error", e);
        }
    }

    /**
     * 从Redis获取交易对最新价格
     * Redis存储格式为字符串(JSON)，key格式：ExchangeNew2:ticker:btcusdt
     * 数据格式：{"amount":"...","buyOne":"...","close":"87008.56000000",...}
     * 取close字段作为最新价格
     *
     * @param symbol 交易对符号（如：BTCUSDT）
     * @return 最新价格，获取失败返回null
     */
    public BigDecimal getLatestPrice(String symbol) {
        if (symbol == null || symbol.trim().isEmpty()) {
            return null;
        }

        try {
            // 构建Redis key：ExchangeNew2:ticker:btcusdt
            String redisKey = buildRedisKey(symbol);
            // 从Redis获取JSON字符串数据
            String tickerData = redisTemplate.opsForValue().get(redisKey);
            if (StringUtils.isBlank(tickerData)) {
                return null;
            }

            // 解析JSON数据，获取close字段
            JSONObject tickerJson = JSON.parseObject(tickerData);
            if (tickerJson == null) {
                return null;
            }

            String closePriceStr = tickerJson.getString("close");
            if (StringUtils.isBlank(closePriceStr)) {
                return null;
            }

            BigDecimal closePrice = new BigDecimal(closePriceStr);

            // 验证价格合理性
            if (closePrice.compareTo(BigDecimal.ZERO) <= 0) {
                return null;
            }

            return closePrice;
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 构建Redis Key
     * 格式: ExchangeNew2:ticker:btcusdt
     *
     * @param symbol 交易对符号（如：BTCUSDT）
     * @return Redis key
     */
    private String buildRedisKey(String symbol) {
        // 将交易对转为小写，符合Redis key格式
        String lowerSymbol = symbol.toLowerCase();
        return String.format("ExchangeNew2:ticker:%s", lowerSymbol);
    }

    /**
     * 获取本地币种对USDT的价格缓存
     *
     * @return 币种对USDT的价格映射
     */
    public Map<String, BigDecimal> getLocalQEPrice() {
        if (SYMBOL_QEPRICE_CACHE.isEmpty()) {
            load();
        }
        return new HashMap<>(SYMBOL_QEPRICE_CACHE);
    }

    /**
     * 批量获取最新价格
     *
     * @param symbols 交易对符号列表
     * @return 价格映射
     */
    public Map<String, BigDecimal> batchGetLatestPrices(List<String> symbols) {
        Map<String, BigDecimal> priceMap = new HashMap<>();

        if (symbols == null || symbols.isEmpty()) {
            return priceMap;
        }
        for (String symbol : symbols) {
            BigDecimal price = getLatestPrice(symbol);
            if (price != null) {
                priceMap.put(symbol, price);
            }
        }

        return priceMap;
    }
}
