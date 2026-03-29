package com.spot.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Redis最新价格获取服务
 * 从BINANCE K线数据中获取最新价格
 */
@Slf4j
@Service
public class RedisLatestPriceService {

    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 从Redis获取交易对最新价格
     * Redis存储格式为有序集合(Sorted Set)，需要获取score最大的那条数据
     * 
     * @param symbol 交易对符号（如：BTCUSDT）
     * @return 最新价格，获取失败返回null
     */
    public BigDecimal getLatestPrice(String symbol) {
        if (symbol == null || symbol.trim().isEmpty()) {
            log.warn("交易对符号为空，无法获取最新价格");
            return null;
        }
        
        try {
            // 构建Redis key：BINANCE:{KLINE:0:0}:btcusdt:1MIN
            String redisKey = buildRedisKey(symbol);
            
            // 从Redis有序集合中获取最新（score最大）的一条数据
            java.util.Set<String> latestDataSet = stringRedisTemplate.opsForZSet().reverseRange(redisKey, 0, 0);
            if (latestDataSet == null || latestDataSet.isEmpty()) {
                log.warn("Redis中未找到价格数据 - Symbol: {}, Key: {}", symbol, redisKey);
                return null;
            }
            
            // 获取最新的价格数据
            String priceData = latestDataSet.iterator().next();
            
            // 解析价格数据
            BigDecimal latestPrice = parseLatestPrice(priceData);
            if (latestPrice != null) {
                log.debug("✅ Redis获取最新价格成功 - Symbol: {}, Price: {}", symbol, latestPrice);
            } else {
                log.warn("Redis价格数据解析失败 - Symbol: {}, Data: {}", symbol, priceData);
            }
            
            return latestPrice;
            
        } catch (Exception e) {
            log.error("从Redis获取最新价格时发生错误 - Symbol: {}", symbol, e);
            return null;
        }
    }

    /**
     * 构建Redis Key
     * 格式: BINANCE:{KLINE:0:0}:symbol:1MIN
     * 
     * @param symbol 交易对符号
     * @return Redis key
     */
    private String buildRedisKey(String symbol) {
        // 将交易对转为小写，符合Redis key格式
        String lowerSymbol = symbol.toLowerCase();
        return String.format("BINANCE:{KLINE:0:0}:%s:1MIN", lowerSymbol);
    }

    /**
     * 解析价格数据
     * 数据格式示例: 0.21747000:115541.00000000!115541.00000000$115540.99000000#115540.99000000@1758018780000
     * 
     * 格式说明:
     * - 开盘价:最高价!最低价$收盘价#成交量@时间戳
     * - 我们需要获取收盘价（最新价格）
     * 
     * @param priceData 价格数据字符串
     * @return 最新价格（收盘价）
     */
    private BigDecimal parseLatestPrice(String priceData) {
        if (priceData == null || priceData.trim().isEmpty()) {
            return null;
        }
        
        try {
            // 数据格式: 0.21747000:115541.00000000!115541.00000000$115540.99000000#115540.99000000@1758018780000
            // 提取收盘价: 找到$符号后面，#符号前面的数据
            
            int dollarIndex = priceData.indexOf('$');
            int hashIndex = priceData.indexOf('#');
            
            if (dollarIndex == -1 || hashIndex == -1 || dollarIndex >= hashIndex) {
                log.warn("价格数据格式不正确，无法找到收盘价 - Data: {}", priceData);
                return null;
            }
            
            String closePriceStr = priceData.substring(dollarIndex + 1, hashIndex);
            
            BigDecimal closePrice = new BigDecimal(closePriceStr);
            
            // 验证价格合理性
            if (closePrice.compareTo(BigDecimal.ZERO) <= 0) {
                log.warn("解析出的价格无效 - Price: {}", closePrice);
                return null;
            }
            
            return closePrice;
            
        } catch (NumberFormatException e) {
            log.error("价格数据数值格式错误 - Data: {}", priceData, e);
            return null;
        } catch (Exception e) {
            log.error("解析价格数据时发生错误 - Data: {}", priceData, e);
            return null;
        }
    }

    /**
     * 批量获取多个交易对的最新价格
     * 
     * @param symbols 交易对符号列表
     * @return 价格映射，key为交易对符号，value为最新价格
     */
    public Map<String, BigDecimal> batchGetLatestPrices(List<String> symbols) {
        Map<String, BigDecimal> priceMap = new HashMap<>();
        
        if (symbols == null || symbols.isEmpty()) {
            return priceMap;
        }
        
        log.info("批量获取Redis最新价格 - 交易对数量: {}", symbols.size());
        
        int successCount = 0;
        int failureCount = 0;
        
        for (String symbol : symbols) {
            BigDecimal price = getLatestPrice(symbol);
            if (price != null) {
                priceMap.put(symbol, price);
                successCount++;
            } else {
                failureCount++;
            }
        }
        
        log.info("批量获取Redis价格完成 - 成功: {} 个, 失败: {} 个, 总计: {} 个", 
                successCount, failureCount, symbols.size());
        
        return priceMap;
    }

    /**
     * 测试Redis连接
     * 
     * @return true如果连接正常
     */
    public boolean testConnection() {
        try {
            // 执行简单的ping命令测试连接
            String result = stringRedisTemplate.getConnectionFactory().getConnection().ping();
            log.info("Redis连接测试成功 - Result: {}", result);
            return true;
        } catch (Exception e) {
            log.error("Redis连接测试失败", e);
            return false;
        }
    }
}
