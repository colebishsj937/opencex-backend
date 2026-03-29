package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.mapper.ConfigCoinSymbolMapper;
import com.spot.service.ConfigCoinSymbolService;
import com.spot.utils.Constant;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 币种配置 Service 实现类
 */
@Service
public class ConfigCoinSymbolServiceImpl extends ServiceImpl<ConfigCoinSymbolMapper, ConfigCoinSymbol> implements ConfigCoinSymbolService {

    @Override
    public List<ConfigCoinSymbol> getOpenCoinSymbols() {
        return list(new LambdaQueryWrapper<ConfigCoinSymbol>()
                .eq(ConfigCoinSymbol::getIsOpen, 1)
                .orderByAsc(ConfigCoinSymbol::getSort)
        );
    }

    @Override
    public ConfigCoinSymbol getConfigCoinSymbol(String coinSymbol) {
        // 先从缓存获取
        ConfigCoinSymbol cached = Constant.COIN_SYMBOL_CONFIG_CACHE.getIfPresent(coinSymbol);
        if (cached != null) {
            return cached;
        }

        // 缓存中没有，从数据库查询
        LambdaQueryWrapper<ConfigCoinSymbol> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ConfigCoinSymbol::getCoinSymbol, coinSymbol);
        queryWrapper.last(" LIMIT 1");
        ConfigCoinSymbol configCoinSymbol = getOne(queryWrapper);

        // 查询到数据后放入缓存
        if (configCoinSymbol != null) {
            Constant.COIN_SYMBOL_CONFIG_CACHE.put(coinSymbol, configCoinSymbol);
        }

        return configCoinSymbol;
    }
}
