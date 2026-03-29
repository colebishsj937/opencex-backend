package com.spot.controller;

import com.spot.enums.ApiResultCode;
import com.spot.req.AccountReq;
import com.spot.req.TransferReq;
import com.spot.req.WithdrawReq;
import com.spot.resp.AccountListResp;
import com.spot.resp.AccountOverviewResp;
import com.spot.resp.AccountWithdrawResp;
import com.spot.resp.ApiResultVo;
import com.spot.service.AccountAssetService;
import com.spot.service.AccountService;
import com.spot.utils.RequestUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;

/**
 * 账户控制器
 */
@RestController
@RequestMapping("/v1")
public class AccountController {

    @Autowired
    private AccountAssetService accountAssetService;

    @Autowired
    private AccountService accountService;

    /**
     * 获取用户资产列表
     * @param request 请求
     * @return 资产列表响应
     */
    @GetMapping("/account/asset/list")
    @ResponseBody
    public ApiResultVo<AccountListResp> getAssetList(HttpServletRequest request) {
        try {
            // 从请求头获取用户ID
            Long uid = RequestUtils.getUserIdFromHeaderOrThrow(request);
            AccountListResp resp = accountAssetService.getUserAssetList(uid);
            return ApiResultVo.success(resp);
        } catch (IllegalArgumentException e) {
            return ApiResultVo.fail(ApiResultCode.USER_NOT_LOGIN.getCode(), ApiResultCode.USER_NOT_LOGIN.getMessage());
        } catch (Exception e) {
            return ApiResultVo.fail(ApiResultCode.QUERY_FAILED.getCode(), "获取资产列表失败: " + e.getMessage());
        }
    }

    /**
     * 获取用户资产总览（现货 + 合约）
     * @param request 请求
     * @return 资产总览响应
     */
    @GetMapping("/account/asset/overview")
    @ResponseBody
    public ApiResultVo<AccountOverviewResp> getAssetOverview(HttpServletRequest request) {
        try {
            // 从请求头获取用户ID
            Long uid = RequestUtils.getUserIdFromHeaderOrThrow(request);
            AccountOverviewResp resp = accountAssetService.getUserAssetOverview(uid);
            return ApiResultVo.success(resp);
        } catch (IllegalArgumentException e) {
            return ApiResultVo.fail(ApiResultCode.USER_NOT_LOGIN.getCode(), ApiResultCode.USER_NOT_LOGIN.getMessage());
        } catch (Exception e) {
            return ApiResultVo.fail(ApiResultCode.QUERY_FAILED.getCode(), "获取资产总览失败: " + e.getMessage());
        }
    }

    /**
     * 内部提现
     */
    @PostMapping(value = "/finance/innerTransfer")
    @ResponseBody
    public ApiResultVo<String> innerTransfer(@RequestBody TransferReq req) {
        return accountService.innerTransfer(req);
    }

    /**
     * 提现
     */
    @PostMapping(value = "/finance/do_withdraw")
    @ResponseBody
    public ApiResultVo<AccountWithdrawResp> doWithdraw(@RequestBody WithdrawReq req) {
        return accountService.doWithdraw(req);
    }

    /**
     * 账户资产划转：
     * 现货 	永续合约账户
     * 现货 	跟单账户
     * 现货 	标准合约账户
     */
    @PostMapping(value = "/exchange/account_transfer")
    @ResponseBody
    public ApiResultVo<String> accountTransfer(@RequestBody AccountReq req) throws Exception {
        try {
            return accountService.accountTransfer(req);
        } catch (Exception e) {
            return ApiResultVo.fail(ApiResultCode.TRANSFER_FAILED.getCode(), ApiResultCode.TRANSFER_FAILED.getMessage() + ": " + e.getMessage());
        }
    }
}
