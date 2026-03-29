package com.spot.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 深度数据价格聚合工具类
 * 实现与Go版本完全一致的精度聚合逻辑
 * 
 * @author system
 * @date 2026-01-29
 */
public class DepthPriceUtil {
    
    private static final Logger log = LoggerFactory.getLogger(DepthPriceUtil.class);
    
    /**
     * 累加数量 - 用于深度图(_depthtrade)
     * 对应Go: AccumulateQuantities
     * 将每一项的数量累加到下一项
     * 
     * @param data 原始深度数据 [[price, amount], ...]
     * @return 累加后的数据
     */
    public static List<List<String>> accumulateQuantities(List<List<String>> data) {
        if (data == null || data.size() <= 1) {
            return data;
        }
        
        // TODO: 实现累加数量
        // 联系作者tg: @maotouying_cc
    }
    
    /**
     * 根据精度聚合价格 - 用于订单簿(_depth_step)
     * 对应Go: AccumulateByPrice
     * 
     * 将相同精度的价格归类并累加数量
     * 例如: precision=2时，88.123和88.156都会归类到88.12
     * 
     * @param data 原始深度数据 [[price, amount], ...]
     * @param decimalPlaces 保留的小数位数
     * @param limit 返回的最大数量
     * @return 聚合后的数据
     */
    public static List<List<String>> accumulateByPrice(List<List<String>> data, 
                                                        int decimalPlaces, 
                                                        int limit) {
        if (data == null || data.isEmpty()) {
            return data;
        }
        
        try {
            // TODO: 实现按价格聚合
            // 联系作者tg: @maotouying_cc
            
        } catch (Exception e) {
            log.error("按价格聚合失败: decimalPlaces={}, limit={}", decimalPlaces, limit, e);
            // 如果聚合失败，返回限制数量的原始数据
            if (limit > 0 && limit < data.size()) {
                return data.subList(0, limit);
            }
            return data;
        }
    }
    
    /**
     * 按价格排序（ask升序，bid降序已由Redis保证）
     * 这里只是确保聚合后的数据顺序正确
     * 
     * @param data 深度数据
     * @param isAsk 是否是ask数据（ask升序，bid降序）
     * @return 排序后的数据
     */
    public static List<List<String>> sortByPrice(List<List<String>> data, boolean isAsk) {
        if (data == null || data.size() <= 1) {
            return data;
        }
        
        try {
            return data.stream()
                    .sorted((a, b) -> {
                        BigDecimal priceA = new BigDecimal(a.get(0));
                        BigDecimal priceB = new BigDecimal(b.get(0));
                        // ask升序（价格从低到高），bid降序（价格从高到低）
                        return isAsk ? priceA.compareTo(priceB) : priceB.compareTo(priceA);
                    })
                    .collect(Collectors.toList());
        } catch (Exception e) {
            log.error("按价格排序失败", e);
            return data;
        }
    }
}

