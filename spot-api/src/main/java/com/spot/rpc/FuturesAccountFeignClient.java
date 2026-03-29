package com.spot.rpc;

import com.spot.dto.FuturesAccountAsset;
import com.spot.req.FuturesTransferReq;
import com.spot.resp.ApiResultVo;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

/**
 * 合约账户 Feign 客户端
 */
@FeignClient(name = "futures-api", path = "/v1/inner/account")
public interface FuturesAccountFeignClient {

    /**
     * 查询用户合约账户余额
     *
     * @param uid 用户ID
     * @return 账户资产信息
     */
    @GetMapping("/balance")
    ApiResultVo<FuturesAccountAsset> getAccountBalanceByUid(@RequestParam("uid") Long uid);

    /**
     * 合约资金划转接口
     * 供外部系统（如spot-api）调用，实现币币和合约之间的资金划转
     *
     * @param transferRequest 划转请求参数
     * @return 划转结果
     */
    @PostMapping("/transfer")
    ApiResultVo<String> transfer(@RequestBody FuturesTransferReq transferRequest);

}
