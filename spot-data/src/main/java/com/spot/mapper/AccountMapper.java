package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.Account;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigDecimal;

/**
 * 账户 Mapper接口
 * 
 * @author system
 * @date 2026-01-20
 */
@Mapper
public interface AccountMapper extends BaseMapper<Account> {

    /**
     * 撤单退币：从冻结余额扣除，增加到可用余额
     * 在数据库层面做原子性的加减操作
     *
     * @param accountId 账户ID
     * @param refundAmount 退币金额
     * @return 更新行数
     */
    int refundFromFrozenToAvailable(@Param("accountId") Long accountId, @Param("refundAmount") BigDecimal refundAmount);

    /**
     * 扣除冻结余额
     *
     * @param accountId 账户ID
     * @param frozenAmount 冻结金额（从coldMoney扣除）
     * @return 更新行数，如果返回0表示冻结余额不足
     */
    int deductFrozenBalance(@Param("accountId") Long accountId, @Param("frozenAmount") BigDecimal frozenAmount);

    /**
     * 增加可用余额
     *
     * @param accountId 账户ID
     * @param availableAmount 可用金额（增加到hotMoney）
     * @return 更新行数
     */
    int addAvailableBalance(@Param("accountId") Long accountId, @Param("availableAmount") BigDecimal availableAmount);

}

