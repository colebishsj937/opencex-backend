package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.Account;

import java.math.BigDecimal;

/**
 * 账户服务接口
 * 
 * @author system
 * @date 2026-01-20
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

}

