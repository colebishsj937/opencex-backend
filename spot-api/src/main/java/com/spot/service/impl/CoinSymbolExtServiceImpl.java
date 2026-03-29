package com.spot.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.CoinSymbolExt;
import com.spot.mapper.CoinSymbolExtMapper;
import com.spot.resp.CoinSymbolExtResp;
import com.spot.service.CoinSymbolExtService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

/**
 * 币种扩展信息 Service 实现类
 */
@Slf4j
@Service
public class CoinSymbolExtServiceImpl extends ServiceImpl<CoinSymbolExtMapper, CoinSymbolExt> implements CoinSymbolExtService {

    /**
     * 默认语言（英文）
     */
    private static final String DEFAULT_LANGUAGE = "en";

    @Override
    public CoinSymbolExtResp getCoinSymbolExtBySymbolAndLang(String coinSymbol, String language) {
        if (StringUtils.isBlank(coinSymbol)) {
            return null;
        }

        // 查询币种扩展信息
        LambdaQueryWrapper<CoinSymbolExt> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(CoinSymbolExt::getCoinSymbol, coinSymbol.toUpperCase())
                .last(" LIMIT 1");
        CoinSymbolExt coinSymbolExt = this.getOne(queryWrapper);

        if (coinSymbolExt == null) {
            return null;
        }

        // 构建响应对象
        CoinSymbolExtResp resp = new CoinSymbolExtResp();
        resp.setCoinSymbol(coinSymbolExt.getCoinSymbol());
        resp.setCoinId(coinSymbolExt.getCoinId());
        resp.setTotalAmount(coinSymbolExt.getTotalAmount());
        resp.setPublishTime(coinSymbolExt.getPublishTime());
        resp.setPublishAmount(coinSymbolExt.getPublishAmount());
        resp.setCurrencyAmount(coinSymbolExt.getCurrencyAmount());
        resp.setOfficialUrl(coinSymbolExt.getOfficialUrl());
        resp.setBlockchainUrl(coinSymbolExt.getBlockchainUrl());
        resp.setMarketValue(coinSymbolExt.getMarketValue());
        resp.setHighestPrice(coinSymbolExt.getHighestPrice());
        resp.setLowestPrice(coinSymbolExt.getLowestPrice());
        resp.setBlockchainBrowser(coinSymbolExt.getBlockchainBrowser());

        // 解析多语言JSON字段
        // shortName
        String shortName = extractLanguageValue(coinSymbolExt.getShortName(), language);
        resp.setShortName(shortName);

        // longName
        String longName = extractLanguageValue(coinSymbolExt.getLongName(), language);
        resp.setLongName(longName);

        // introduction
        String introduction = extractLanguageValue(coinSymbolExt.getIntroduction(), language);
        resp.setIntroduction(introduction);

        return resp;
    }

    /**
     * 从JSON字符串中提取指定语言的值
     * 如果没有该语言数据则返回英文（en）的值
     *
     * @param jsonStr  JSON字符串
     * @param language 语言代码（可能是 zh-CN, en, zh_CN 等格式）
     * @return 对应语言的值，如果都不存在则返回null
     */
    private String extractLanguageValue(String jsonStr, String language) {
        if (StringUtils.isBlank(jsonStr)) {
            return null;
        }

        try {
            JSONObject jsonObject = JSON.parseObject(jsonStr);
            if (jsonObject == null) {
                return null;
            }


            // 先尝试获取指定语言的值（使用标准化后的语言代码）
            String value = jsonObject.getString(language);
            if (StringUtils.isNotBlank(value)) {
                return value;
            }

            // 如果没有指定语言的值，尝试获取英文（en）的值
            if (!DEFAULT_LANGUAGE.equals(language)) {
                value = jsonObject.getString(DEFAULT_LANGUAGE);
                if (StringUtils.isNotBlank(value)) {
                    return value;
                }
            }

            // 如果都没有，返回第一个非空值
            for (String key : jsonObject.keySet()) {
                String val = jsonObject.getString(key);
                if (StringUtils.isNotBlank(val)) {
                    return val;
                }
            }

            return null;
        } catch (Exception e) {
            log.warn("解析JSON多语言数据失败 - jsonStr: {}, language: {}", jsonStr, language, e);
            // 如果解析失败，可能是普通字符串，直接返回
            return jsonStr;
        }
    }
}
