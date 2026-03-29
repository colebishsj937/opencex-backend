package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.Mainnet;
import com.spot.entity.MainnetCoin;

import java.util.List;

/**
 * 主网服务接口
 */
public interface MainnetService extends IService<Mainnet> {
    
    /**
     * 根据币种符号和主网名称查询主网币种信息
     * @param coinSymbol 币种符号
     * @param mainnet 主网名称
     * @return 主网币种信息
     */
    MainnetCoin findByCoinSymbolAndMainnet(String coinSymbol, String mainnet);
    
    /**
     * 根据币种名称和基础代币查询主网信息（适配老服务的查询方式）
     * 新服务中：通过mainnet_coin表的coinSymbol查询，然后关联mainnet表获取baseToken
     * @param coinName 币种名称（对应config_coin_symbol表的name字段）
     * @param baseToken 基础代币（对应mainnet表的baseToken字段）
     * @return 主网币种信息（包含mainnet信息）
     */
    MainnetCoin findByCoinAndBaseCoin(String coinName, String baseToken);
    
    /**
     * 根据币种符号查询所有开放充值的网络列表
     * @param coinSymbol 币种符号
     * @return 开放充值的网络列表
     */
    List<MainnetCoin> findDepositMainnetsByCoinSymbol(String coinSymbol);

    /**
     * 根据币种符号查询所有开放提现的网络列表
     * @param coinSymbol 币种符号
     * @return 开放提现的网络列表
     */
    List<MainnetCoin> findWithdrawMainnetsByCoinSymbol(String coinSymbol);
}

