package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.CurrencyCoin;

import java.util.List;

/**
 * 法币表服务接口
 */
public interface CurrencyCoinService extends IService<CurrencyCoin> {
    /**
     * 获取所有法币配置
     *
     * @return 法币配置列表
     */
    List<CurrencyCoin> getAllCurrencyCoin();
}
