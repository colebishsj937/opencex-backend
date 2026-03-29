package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.spot.entity.Account;
import com.spot.entity.AccountRecord;
import com.spot.entity.TransactionWithdrawCrypto;
import com.spot.enums.AccountRecordOperateType;
import com.spot.enums.AccountRecordStatus;
import com.spot.enums.AccountRecordType;
import com.spot.mapper.AccountMapper;
import com.spot.mapper.TransactionWithdrawCryptoMapper;
import com.spot.service.AccountRecordService;
import com.spot.service.WithdrawCryptoService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Service
@Slf4j
public class WithdrawCryptoServiceImpl implements WithdrawCryptoService {

    @Autowired
    private TransactionWithdrawCryptoMapper transactionWithdrawCryptoMapper;
    @Autowired
    private AccountMapper accountMapper;
    @Autowired
    private AccountRecordService accountRecordService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean withdraw(TransactionWithdrawCrypto withdrawCrypto, String originSymbol) throws Exception {
        Integer uid = withdrawCrypto.getUid();
        BigDecimal amount = withdrawCrypto.getAmount();
        BigDecimal fee = withdrawCrypto.getFee() != null ? withdrawCrypto.getFee() : BigDecimal.ZERO;
        BigDecimal totalAmount = amount.add(fee);

        // check balance in account table
        LambdaQueryWrapper<Account> qw = new LambdaQueryWrapper<>();
        qw.eq(Account::getUid, uid).eq(Account::getSymbol, originSymbol).last("LIMIT 1");
        Account account = accountMapper.selectOne(qw);
        if (account == null || account.getHotMoney() == null || account.getHotMoney().compareTo(totalAmount) < 0) {
            throw new Exception("余额不足");
        }

        // insert withdraw record
        transactionWithdrawCryptoMapper.insert(withdrawCrypto);

        // create account records instead of Transaction-based billing
        try {
            AccountRecord outRecord = new AccountRecord();
            outRecord.setUid(uid != null ? uid.longValue() : null);
            outRecord.setAmount(totalAmount);
            outRecord.setSource("transaction_withdraw_crypto");
            outRecord.setLinkId(withdrawCrypto.getId() != null ? withdrawCrypto.getId() : 0L);
            outRecord.setRemark("withdraw.apply." + withdrawCrypto.getSymbol());
            outRecord.setType(AccountRecordType.WITHDRAW_APPLY.getCode());
            outRecord.setOperateType(AccountRecordOperateType.SUBTRACT.getCode());
            outRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
            outRecord.setIsChanges(1);
            outRecord.setCtime(LocalDateTime.now());
            outRecord.setMtime(LocalDateTime.now());
            accountRecordService.save(outRecord);

            AccountRecord inRecord = new AccountRecord();
            inRecord.setUid(1L);
            inRecord.setAmount(totalAmount);
            inRecord.setSource("transaction_withdraw_crypto");
            inRecord.setLinkId(withdrawCrypto.getId() != null ? withdrawCrypto.getId() : 0L);
            inRecord.setRemark("withdraw.apply." + withdrawCrypto.getSymbol());
            inRecord.setType(AccountRecordType.TRANSFER_IN.getCode());
            inRecord.setOperateType(AccountRecordOperateType.ADD.getCode());
            inRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
            inRecord.setIsChanges(1);
            inRecord.setCtime(LocalDateTime.now());
            inRecord.setMtime(LocalDateTime.now());
            accountRecordService.save(inRecord);
        } catch (Exception e) {
            throw new Exception("记账失败: " + e.getMessage(), e);
        }

        // update account balance
        account.setHotMoney(account.getHotMoney().subtract(totalAmount));
        account.setMtime(java.time.LocalDateTime.now());
        accountMapper.updateById(account);

        return true;
    }
}


