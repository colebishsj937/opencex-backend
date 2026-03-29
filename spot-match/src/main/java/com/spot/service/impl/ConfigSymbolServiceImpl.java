package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.ConfigSymbol;
import com.spot.mapper.ConfigSymbolMapper;
import com.spot.service.ConfigSymbolService;
import com.spot.utils.Constant;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 交易对配置 Service 实现类
 */
@Service
public class ConfigSymbolServiceImpl extends ServiceImpl<ConfigSymbolMapper, ConfigSymbol> implements ConfigSymbolService {

    @Override
    public List<ConfigSymbol> getOpenSymbols() {
        return list(new LambdaQueryWrapper<ConfigSymbol>()
                .eq(ConfigSymbol::getIsOpen, 1)
                .orderByAsc(ConfigSymbol::getSort)
        );
    }

    @Override
    public ConfigSymbol getConfigSymbol(String symbol) {
        // 先从缓存获取
        ConfigSymbol cached = Constant.SYMBOL_CONFIG_CACHE.getIfPresent(symbol);
        if (cached != null) {
            return cached;
        }

        // 缓存中没有，从数据库查询
        LambdaQueryWrapper<ConfigSymbol> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(ConfigSymbol::getSymbol, symbol);
        queryWrapper.last(" LIMIT 1");
        ConfigSymbol configSymbol = getOne(queryWrapper);

        // 查询到数据后放入缓存
        if (configSymbol != null) {
            Constant.SYMBOL_CONFIG_CACHE.put(symbol, configSymbol);
        }

        return configSymbol;
    }
}
