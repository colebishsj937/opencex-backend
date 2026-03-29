package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.Mainnet;
import com.spot.entity.MainnetCoin;
import com.spot.enums.OpenStatus;
import com.spot.mapper.MainnetCoinMapper;
import com.spot.mapper.MainnetMapper;
import com.spot.service.MainnetService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 主网服务实现类
 */
@Service
public class MainnetServiceImpl extends ServiceImpl<MainnetMapper, Mainnet> implements MainnetService {

    @Autowired
    private MainnetCoinMapper mainnetCoinMapper;
    
    @Autowired
    private MainnetMapper mainnetMapper;

    @Override
    public MainnetCoin findByCoinSymbolAndMainnet(String coinSymbol, String mainnet) {
        LambdaQueryWrapper<MainnetCoin> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MainnetCoin::getCoinSymbol, coinSymbol);
        wrapper.eq(MainnetCoin::getMainnet, mainnet);
        wrapper.last("LIMIT 1");
        return mainnetCoinMapper.selectOne(wrapper);
    }

    @Override
    public MainnetCoin findByCoinAndBaseCoin(String coinName, String baseToken) {
        // 新服务表结构：mainnet_coin表存储coinSymbol和mainnet，mainnet表存储mainnet和baseToken
        // 查询逻辑：
        // 1. 先通过mainnet_coin表的coinSymbol查询，获取mainnet
        // 2. 再通过mainnet表的mainnet和baseToken查询，确认匹配
        
        // 根据coinName（对应config_coin_symbol表的name，实际存储的是coinSymbol）查询mainnet_coin
        LambdaQueryWrapper<MainnetCoin> coinWrapper = new LambdaQueryWrapper<>();
        coinWrapper.eq(MainnetCoin::getCoinSymbol, coinName);
        coinWrapper.last("LIMIT 1");
        MainnetCoin mainnetCoin = mainnetCoinMapper.selectOne(coinWrapper);
        
        if (mainnetCoin == null) {
            return null;
        }
        
        // 根据mainnet和baseToken查询mainnet表，确认匹配
        LambdaQueryWrapper<Mainnet> mainnetWrapper = new LambdaQueryWrapper<>();
        mainnetWrapper.eq(Mainnet::getMainnet, mainnetCoin.getMainnet());
        mainnetWrapper.eq(Mainnet::getBaseToken, baseToken);
        mainnetWrapper.eq(Mainnet::getStatus, OpenStatus.OPEN.getCode()); // 只查询启用的主网
        mainnetWrapper.last("LIMIT 1");
        Mainnet mainnet = mainnetMapper.selectOne(mainnetWrapper);
        
        if (mainnet == null) {
            return null;
        }
        
        return mainnetCoin;
    }

    @Override
    public List<MainnetCoin> findDepositMainnetsByCoinSymbol(String coinSymbol) {
        LambdaQueryWrapper<MainnetCoin> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MainnetCoin::getCoinSymbol, coinSymbol);
        wrapper.eq(MainnetCoin::getDepositOpen, OpenStatus.OPEN.getCode()); // 只查询开放充值的网络
        wrapper.orderByAsc(MainnetCoin::getSort); // 按 sort 字段排序
        return mainnetCoinMapper.selectList(wrapper);
    }

    @Override
    public List<MainnetCoin> findWithdrawMainnetsByCoinSymbol(String coinSymbol) {
        LambdaQueryWrapper<MainnetCoin> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(MainnetCoin::getCoinSymbol, coinSymbol);
        wrapper.eq(MainnetCoin::getWithdrawOpen, OpenStatus.OPEN.getCode()); // 只查询开放提现的网络
        wrapper.orderByAsc(MainnetCoin::getSort); // 按 sort 字段排序
        return mainnetCoinMapper.selectList(wrapper);
    }
}

