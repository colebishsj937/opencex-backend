package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.UserDepositAddr;
import com.spot.req.GetDepositAddressReq;
import com.spot.resp.GetDepositAddressResp;

import java.util.List;

/**
 * 用户充值地址服务接口
 */
public interface UserDepositAddrService extends IService<UserDepositAddr> {

    /**
     * 获取充值地址
     *
     * @param req 请求参数
     * @return 充值地址响应
     */
    GetDepositAddressResp getDepositAddress(GetDepositAddressReq req);

    /**
     * 根据地址哈希查询记录
     *
     * @param addressHash 地址哈希
     * @param mainCoinType 主币种类型（可选）
     * @return 充值地址列表
     */
    List<UserDepositAddr> findByAddressHash(String addressHash, String mainCoinType);
}
