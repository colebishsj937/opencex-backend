package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.ConfigSymbol;

import java.util.List;

/**
 * 交易对配置 Service 接口
 */
public interface ConfigSymbolService extends IService<ConfigSymbol> {

    /**
     * 获取开放交易的币对列表（isOpen = 1）
     *
     * @return 开放交易的币对列表
     */
    List<ConfigSymbol> getOpenSymbols();

    /**
     * 获取指定交易对配置
     *
     * @param symbol 交易对符号
     * @return 交易对配置
     */
    ConfigSymbol getConfigSymbol(String symbol);
}
