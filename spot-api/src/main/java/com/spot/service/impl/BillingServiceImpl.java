package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.spot.entity.Account;
import com.spot.entity.AccountRecord;
import com.spot.enums.AccountRecordOperateType;
import com.spot.enums.AccountRecordStatus;
import com.spot.mapper.AccountMapper;
import com.spot.service.AccountRecordService;
import com.spot.service.BillingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 简单的 BillingService 实现（用于本地联调/测试）。
 * 生产环境请替换为完整的记账实现。
 */
@Service
@Slf4j
public class BillingServiceImpl implements BillingService {

    @Autowired
    private AccountRecordService accountRecordService;
    @Autowired
    private AccountMapper accountMapper;

    @Override
    public boolean transfer(AccountRecord record, int scene) {
        log.info("BillingService.transfer called, scene={}, record={}", scene, record);
        try {
            if (record == null) return false;
            String symbol = record.getSymbol();
            Long uid = record.getUid();
            java.math.BigDecimal amt = record.getAmount() != null ? record.getAmount() : java.math.BigDecimal.ZERO;

            if (symbol == null) {
                log.error("BillingService.transfer: record.symbol is null, refuse to update balances, record={}", record);
                return false;
            }

            // lock account
            LambdaQueryWrapper<Account> qw = new LambdaQueryWrapper<>();
            qw.eq(Account::getUid, uid).eq(Account::getSymbol, symbol).last("LIMIT 1 FOR UPDATE");
            Account acc = accountMapper.selectOne(qw);
            if (acc == null) {
                // create account for add operations, refuse for subtract
                if (AccountRecordOperateType.ADD.getCode().equals(record.getOperateType())) {
                    Account newAcc = new Account();
                    newAcc.setUid(uid);
                    newAcc.setSymbol(symbol);
                    newAcc.setHotMoney(amt);
                    newAcc.setCtime(LocalDateTime.now());
                    newAcc.setMtime(LocalDateTime.now());
                    accountMapper.insert(newAcc);
                } else {
                    log.error("BillingService.transfer: account not found for subtract uid={}, symbol={}", uid, symbol);
                    return false;
                }
            } else {
                java.math.BigDecimal nowHot = acc.getHotMoney() != null ? acc.getHotMoney() : java.math.BigDecimal.ZERO;
                if (AccountRecordOperateType.ADD.getCode().equals(record.getOperateType())) {
                    acc.setHotMoney(nowHot.add(amt));
                } else {
                    if (nowHot.compareTo(amt) < 0) {
                        log.error("BillingService.transfer: insufficient funds uid={}, symbol={}, need={}, have={}", uid, symbol, amt, nowHot);
                        return false;
                    }
                    acc.setHotMoney(nowHot.subtract(amt));
                }
                acc.setMtime(LocalDateTime.now());
                accountMapper.updateById(acc);
            }

            // persist record
            record.setStatus(AccountRecordStatus.COMPLETED.getCode());
            record.setCtime(LocalDateTime.now());
            record.setMtime(LocalDateTime.now());
            accountRecordService.save(record);
            return true;
        } catch (Exception e) {
            log.error("BillingService.transfer failed, record={}, error={}", record, e.getMessage(), e);
            return false;
        }
    }

    @Override
    public boolean batchTransfer(List<AccountRecord> records, int scene) {
        log.info("BillingService.batchTransfer called, scene={}, records.size={}", scene, records != null ? records.size() : 0);
        if (records == null || records.isEmpty()) return true;
        boolean allOk = true;
        for (AccountRecord r : records) {
            boolean ok = transfer(r, scene);
            if (!ok) allOk = false;
        }
        return allOk;
    }
}


