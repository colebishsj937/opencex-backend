package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.Account;
import com.spot.mapper.AccountMapper;
import com.spot.service.AccountService;
import com.spot.utils.TimeUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 账户服务实现类
 * 
 * @author system
 * @date 2026-01-20
 */
@Slf4j
@Service
public class AccountServiceImpl extends ServiceImpl<AccountMapper, Account> implements AccountService {

    @Autowired
    private AccountMapper accountMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Account getByUidAndSymbol(Long uid, String symbol) {
        if (uid == null || symbol == null || symbol.trim().isEmpty()) {
            log.warn("查询账户参数无效 - Uid: {}, Symbol: {}", uid, symbol);
            return null;
        }

        // 使用 MyBatis Plus 的 LambdaQueryWrapper 查询
        LambdaQueryWrapper<Account> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Account::getUid, uid)
                .eq(Account::getSymbol, symbol)
                .last(" LIMIT 1");

        Account account = accountMapper.selectOne(queryWrapper);

        // 如果不存在则新建
        if (account == null) {
            log.info("账户不存在，创建新账户 - Uid: {}, Symbol: {}", uid, symbol);
            account = new Account();
            account.setUid(uid);
            account.setSymbol(symbol);
            account.setHotMoney(BigDecimal.ZERO);
            account.setColdMoney(BigDecimal.ZERO);
            account.setWithdrawMoney(BigDecimal.ZERO);
            account.setCtime(TimeUtils.now());
            account.setMtime(TimeUtils.now());

            int insertResult = baseMapper.insert(account);
            if (insertResult > 0) {
                log.info("✅ 新账户创建成功 - AccountId: {}, Uid: {}, Symbol: {}", 
                        account.getId(), uid, symbol);
            } else {
                log.error("❌ 新账户创建失败 - Uid: {}, Symbol: {}", uid, symbol);
                return null;
            }
        }

        return account;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int refundFromFrozenToAvailable(Long accountId, BigDecimal refundAmount) {
        if (accountId == null || refundAmount == null || refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("撤单退币参数无效 - AccountId: {}, RefundAmount: {}", accountId, refundAmount);
            return 0;
        }

        int updateResult = accountMapper.refundFromFrozenToAvailable(accountId, refundAmount);
        if (updateResult > 0) {
            log.info("✅ 撤单退币成功 - AccountId: {}, RefundAmount: {}", accountId, refundAmount);
        } else {
            log.warn("⚠️ 撤单退币失败，可能是冻结余额不足 - AccountId: {}, RefundAmount: {}", accountId, refundAmount);
        }

        return updateResult;
    }

    @Override
    public int deductFrozenBalance(Long accountId, BigDecimal frozenAmount) {
        return accountMapper.deductFrozenBalance(accountId, frozenAmount);
    }

    @Override
    public int addAvailableBalance(Long accountId, BigDecimal availableAmount) {
        return accountMapper.addAvailableBalance(accountId, availableAmount);
    }
}

