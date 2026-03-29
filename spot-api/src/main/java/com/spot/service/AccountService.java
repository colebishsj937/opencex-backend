package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.Account;
import com.spot.req.AccountReq;
import com.spot.req.TransferReq;
import com.spot.req.WithdrawReq;
import com.spot.resp.AccountWithdrawResp;
import com.spot.resp.ApiResultVo;

import java.math.BigDecimal;

/**
 * 账户服务接口
 */
public interface AccountService extends IService<Account> {

    /**
     * 根据用户ID和币种查询
     */
    Account getByUidAndSymbol(Long uid, String symbol);

    /**
     * 撤单退币：从冻结余额扣除，增加到可用余额
     * 在数据库层面做原子性的加减操作
     *
     * @param accountId 账户ID
     * @param refundAmount 退币金额
     * @return 更新行数，如果返回0表示冻结余额不足
     */
    int refundFromFrozenToAvailable(Long accountId, BigDecimal refundAmount);

    /**
     * 扣除冻结余额
     *
     * @param accountId 账户ID
     * @param frozenAmount 冻结金额（从coldMoney扣除）
     * @return 更新行数，如果返回0表示冻结余额不足
     */
    int deductFrozenBalance(Long accountId, BigDecimal frozenAmount);

    /**
     * 增加可用余额
     *
     * @param accountId 账户ID
     * @param availableAmount 可用金额（增加到hotMoney）
     * @return 更新行数
     */
    int addAvailableBalance(Long accountId, BigDecimal availableAmount);

    /**
     * 增加冻结余额
     *
     * @param accountId 账户ID
     * @param frozenAmount 冻结金额（增加到coldMoney）
     * @return 更新行数
     */
    int addFrozenBalance(Long accountId, BigDecimal frozenAmount);

    /**
     * 冻结金额：从可用余额扣除，增加到冻结余额
     * 在数据库层面做原子性的加减操作
     *
     * @param accountId 账户ID
     * @param freezeAmount 冻结金额
     * @return 更新行数，如果返回0表示可用余额不足
     */
    int freezeFromAvailableToFrozen(Long accountId, BigDecimal freezeAmount);

    /**
     * 扣除可用余额
     *
     * @param accountId 账户ID
     * @param availableAmount 可用金额（从hotMoney扣除）
     * @return 更新行数，如果返回0表示可用余额不足
     */
    int deductAvailableBalance(Long accountId, BigDecimal availableAmount);

    /**
     * 从可用余额转到提现金额：从可用余额扣除，增加到提现金额
     * 在数据库层面做原子性的加减操作
     *
     * @param accountId 账户ID
     * @param withdrawAmount 提现金额
     * @return 更新行数，如果返回0表示可用余额不足
     */
    int freezeFromAvailableToWithdraw(Long accountId, BigDecimal withdrawAmount);

    /**
     * 内部提现
     */
    ApiResultVo<String> innerTransfer(TransferReq req);

    /**
     * 提现
     */
    ApiResultVo<AccountWithdrawResp> doWithdraw(WithdrawReq req);

    /**
     * 账户资产划转
     */
    ApiResultVo<String> accountTransfer(AccountReq req) throws Exception;

}
