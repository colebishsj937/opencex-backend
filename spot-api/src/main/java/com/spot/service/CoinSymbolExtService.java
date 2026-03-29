package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.CoinSymbolExt;
import com.spot.resp.CoinSymbolExtResp;

/**
 * 币种扩展信息 Service 接口
 */
public interface CoinSymbolExtService extends IService<CoinSymbolExt> {

    /**
     * 根据币种和语言查询币种扩展信息
     * 如果没有该语言数据则获取英文（en）
     *
     * @param coinSymbol 币种符号
     * @param language   语言代码
     * @return 币种扩展信息响应
     */
    CoinSymbolExtResp getCoinSymbolExtBySymbolAndLang(String coinSymbol, String language);
}
