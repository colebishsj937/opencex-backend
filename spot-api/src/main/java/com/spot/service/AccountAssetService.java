package com.spot.service;

import com.spot.resp.AccountListResp;
import com.spot.resp.AccountOverviewResp;

/**
 * 账户资产服务接口
 */
public interface AccountAssetService {

    /**
     * 获取用户资产列表
     * @param uid 用户ID
     * @return 资产列表响应，包含资产列表和总金额（USDT计价）
     */
    AccountListResp getUserAssetList(Long uid);

    /**
     * 获取用户资产总览（现货 + 合约）
     * @param uid 用户ID
     * @return 资产总览响应，包含现货和合约资产
     */
    AccountOverviewResp getUserAssetOverview(Long uid);
}
