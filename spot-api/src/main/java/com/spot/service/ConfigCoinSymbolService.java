package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.ConfigCoinSymbol;

import java.util.List;

/**
 * 币种配置 Service 接口
 */
public interface ConfigCoinSymbolService extends IService<ConfigCoinSymbol> {

    /**
     * 获取所有开放的币种配置（is_open = 1）
     *
     * @return 开放的币种配置列表
     */
    List<ConfigCoinSymbol> getOpenCoinSymbols();

    /**
     * 获取指定币种配置
     * 先从缓存获取，如果缓存中没有则从数据库查询并放入缓存
     *
     * @param coinSymbol 币种符号
     * @return 币种配置对象，如果不存在返回null
     */
    ConfigCoinSymbol getConfigCoinSymbol(String coinSymbol);

    /**
     * 获取所有开放的币种配置（is_open = 1）
     * 与 getOpenCoinSymbols 功能相同，保持兼容性
     *
     * @return 开放的币种配置列表
     */
    List<ConfigCoinSymbol> getAllIsOpen();

    /**
     * 根据币种符号获取币种配置（兼容老服务方法名）
     */
    ConfigCoinSymbol getByCoinSymbol(String coinSymbol);

    /**
     * 根据合约地址获取币种配置
     */
    ConfigCoinSymbol getCoinSymbolByContractAddress(String contractAddress);

    /**
     * 获取币种显示名称
     */
    String getShowName(String coinSymbol);

    /**
     * 获取所有开放提现的币种配置（is_open = 1 且 withdraw_open = 1）
     *
     * @return 开放提现的币种配置列表
     */
    List<ConfigCoinSymbol> getOpenWithdrawCoinSymbols();
}
