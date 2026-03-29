package com.spot.start;

import com.spot.entity.ConfigSymbol;
import com.spot.mq.TradeResultConsumerManager;
import com.spot.service.ConfigSymbolService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * <p>
 * 交易结果消费者加载器 - 项目启动时创建MQ消费者监听撮合引擎结果
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Component
@Slf4j
public class TradeResultConsumerLoader implements CommandLineRunner {

    @Autowired
    private ConfigSymbolService configSymbolService;

    @Autowired
    private TradeResultConsumerManager tradeResultConsumerManager;

    @Override
    public void run(String... args) throws Exception {
        log.info("🚀 开始初始化交易结果MQ消费者...");
        long startTime = System.currentTimeMillis();
        
        try {
            // 1. 获取所有开放交易的币对
            log.info("📋 步骤1: 获取所有开放交易的币对...");
            List<ConfigSymbol> openConfigSymbols = configSymbolService.getOpenSymbols();
            log.info("✅ 步骤1完成: 获取到 {} 个开放交易币对", openConfigSymbols.size());

            if (openConfigSymbols.isEmpty()) {
                log.warn("没有找到开放交易的币对，跳过MQ消费者创建");
                return;
            }

            // 2. 提取交易对符号列表
            List<String> openSymbols = openConfigSymbols.stream()
                    .map(ConfigSymbol::getSymbol)
                    .collect(Collectors.toList());

            // 3. 为所有开放的交易对创建MQ消费者
            log.info("📋 步骤2: 为 {} 个交易对创建交易结果MQ消费者...", openSymbols.size());
            int successCount = tradeResultConsumerManager.createConsumersForSymbols(openSymbols);
            log.info("✅ 步骤2完成: 成功创建 {}/{} 个消费者", successCount, openSymbols.size());

            // 4. 打印消费者状态
            log.info("📊 MQ消费者状态: {}", tradeResultConsumerManager.getConsumerStatus());

            long endTime = System.currentTimeMillis();
            long duration = (endTime - startTime) / 1000;
            log.info("🎉 交易结果MQ消费者初始化完成！总耗时: {} 秒", duration);

        } catch (Exception e) {
            long endTime = System.currentTimeMillis();
            long duration = (endTime - startTime) / 1000;
            log.error("❌ 初始化交易结果MQ消费者时发生严重错误，已耗时: {} 秒", duration, e);
            // 注意：MQ消费者创建失败不应该影响应用启动，所以这里不抛出异常
        }
    }
}
