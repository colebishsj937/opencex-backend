package com.spot.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.spot.config.UdunProperties;
import com.spot.entity.*;
import com.spot.enums.AccountRecordOperateType;
import com.spot.enums.AccountRecordStatus;
import com.spot.enums.AccountRecordType;
import com.spot.mapper.AccountMapper;
import com.spot.mapper.TransactionDepositCryptoMapper;
import com.spot.mapper.TransactionWithdrawCryptoMapper;
import com.spot.mapper.UserDepositAddrMapper;
import com.spot.req.CallbackReq;
import com.spot.service.AccountRecordService;
import com.spot.service.CallbackService;
import com.spot.service.ConfigCoinSymbolService;
import com.spot.service.MainnetService;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 回调服务实现类
 * Created by nob.
 */
@Service
public class CallbackServiceImpl implements CallbackService {

    protected Logger logger = LoggerFactory.getLogger(getClass());

    @Autowired
    private UdunProperties properties;
    @Autowired
    private ConfigCoinSymbolService configCoinSymbolService;
    @Autowired
    private MainnetService mainnetService;
    @Autowired
    private TransactionDepositCryptoMapper transactionDepositCryptoMapper;
    @Autowired
    private TransactionWithdrawCryptoMapper transactionWithdrawCryptoMapper;
    @Autowired
    private UserDepositAddrMapper userDepositAddrMapper;
    @Autowired
    private AccountMapper accountMapper;
    @Autowired
    private AccountRecordService accountRecordService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public TransactionDepositCrypto saveOrUpdateDeposit(String symbol, String addrTo, String txid, BigDecimal amount, String mainnet, UserDepositAddr depositAddr) {
        if (symbol == null || addrTo == null || txid == null) {
            logger.error("required params is empty, symbol={}, addrTo={}, txid={}", symbol, addrTo, txid);
            return null;
        }
        symbol = StringUtils.trim(symbol.toUpperCase());
        addrTo = StringUtils.trim(addrTo);
        txid = StringUtils.trim(txid);

        // check existing
        List<TransactionDepositCrypto> exists = transactionDepositCryptoMapper.selectList(
                new LambdaQueryWrapper<TransactionDepositCrypto>()
                        .eq(TransactionDepositCrypto::getTxid, txid)
                        .eq(TransactionDepositCrypto::getAddressTo, addrTo)
        );
        if (exists != null && !exists.isEmpty()) {
            logger.info("saveOrUpdateDeposit: deposit already exists txid={}", txid);
            return exists.get(0);
        }

        if (depositAddr == null) {
            logger.error("user deposit addr not found: address={}", addrTo);
            return null;
        }

        TransactionDepositCrypto depositCrypto = new TransactionDepositCrypto();
        depositCrypto.setUid(depositAddr.getUid());
        depositCrypto.setSymbol(symbol);
        depositCrypto.setAmount(amount);
        depositCrypto.setAddressTo(addrTo);
        depositCrypto.setTxid(txid);
        depositCrypto.setMainnet(mainnet);
        depositCrypto.setConfirmations(0);
        depositCrypto.setCreatedAt(java.time.LocalDateTime.now());
        depositCrypto.setUpdatedAt(java.time.LocalDateTime.now());
        depositCrypto.setStatus(2);
        transactionDepositCryptoMapper.insert(depositCrypto);

        // try top-up
        try {
            toRecharge(depositCrypto);
        } catch (Exception e) {
            logger.error("recharge failed for txid={}, error={}", txid, e.getMessage(), e);
        }
        return depositCrypto;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void tradeCallback(CallbackReq req) {
        // 验证签名
        if (!verifyUdunSign(req.getBody(), req.getNonce(), req.getTimestamp(), req.getSign())) {
            logger.info("Udun回调验签失败，拒绝处理");
            return;
        }

        // 解析回调数据
        CallBack callBack = parseCallbackBody(req.getBody());
        if (callBack == null) {
            return;
        }

        logger.info("钱包回调函数 callBack:{}", callBack);
        if (StringUtils.isEmpty(callBack.getBusinessId())) {
            //充值
            handleDepositCallback(callBack);
        } else {
            //提现
            handleWithdrawCallback(callBack);
        }
    }

    /**
     * 解析回调请求体
     */
    private CallBack parseCallbackBody(String body) {
        CallBack callBack = JSON.parseObject(body, CallBack.class);
        if (callBack == null) {
            String bodyPreview = body != null && body.length() > 100 ? body.substring(0, 100) + "..." : body;
            logger.error("回调数据解析失败, body={}", bodyPreview);
        }
        return callBack;
    }

    private BigDecimal calculateActualAmount(String amountStr, String decimalsStr) {
        BigDecimal original = new BigDecimal(amountStr);
        int decimals = 0;
        try {
            decimals = Integer.parseInt(decimalsStr);
        } catch (Exception e) {
        }
        if (decimals <= 0) {
            return original;
        }
        return original.divide(BigDecimal.TEN.pow(decimals));
    }

    private boolean validateDepositAmount(BigDecimal actualAmount, com.spot.entity.ConfigCoinSymbol coinSymbol, String txId) {
        if (coinSymbol == null) return false;
        if (coinSymbol.getDepositOpen() == null || coinSymbol.getDepositOpen() == 0) {
            logger.warn("币种未开启充值: {}", coinSymbol.getCoinSymbol());
            return false;
        }
        return true;
    }

    private String getBaseToken(String mainCoinType) {
        // 简化映射，兼容老实现
        if ("195".equals(mainCoinType)) return "TRX";
        if ("60".equals(mainCoinType)) return "ETH";
        if ("2510".equals(mainCoinType)) return "BSC";
        return "BSC";
    }

    private UserDepositAddr findUserDepositAddr(String address) {
        String addrHash = generateAddressHash(address);
        if (addrHash == null) return null;
        java.util.List<UserDepositAddr> matched = userDepositAddrMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<UserDepositAddr>()
                        .eq(UserDepositAddr::getAddressHash, addrHash)
                        .last("LIMIT 1")
        );
        if (matched == null || matched.isEmpty()) {
            return null;
        }
        return matched.get(0);
    }

    private String generateAddressHash(String address) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(address.toLowerCase().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) sb.append('0');
                sb.append(hex);
            }
            return sb.toString();
        } catch (Exception e) {
            logger.error("生成地址哈希失败", e);
            return null;
        }
    }

    private void toRecharge(TransactionDepositCrypto depositCrypto) throws Exception {
        // mark completed and set times
        depositCrypto.setStatus(2);
        depositCrypto.setDepositCompletedTime(java.time.LocalDateTime.now());
        depositCrypto.setUpdatedAt(java.time.LocalDateTime.now());
        transactionDepositCryptoMapper.updateById(depositCrypto);

        // perform income bill
        incomeBill(depositCrypto);

        // if main chain swap required, run changeBill
        com.spot.entity.ConfigCoinSymbol coinSymbol = configCoinSymbolService.getByCoinSymbol(depositCrypto.getSymbol());
        if (coinSymbol != null && coinSymbol.getMainChainType() != null && coinSymbol.getMainChainType() == 2) {
            changeBill(depositCrypto, coinSymbol);
        }

        // deposit lock
        if (coinSymbol != null && coinSymbol.getIsOpen() != null && coinSymbol.getIsOpen() == 1) {
            rechargeLock(depositCrypto);
        }
    }

    private void incomeBill(TransactionDepositCrypto depositCrypto) {
        Integer uid = depositCrypto.getUid();
        java.math.BigDecimal amount = depositCrypto.getAmount();
        try {
            AccountRecord inRecord = new AccountRecord();
            inRecord.setUid(uid != null ? uid.longValue() : null);
            inRecord.setAmount(amount);
            inRecord.setSource("transaction_deposit_crypto");
            inRecord.setLinkId((long) depositCrypto.getId());
            inRecord.setRemark("deposit.income." + depositCrypto.getSymbol());
            inRecord.setType(AccountRecordType.TRANSFER_IN.getCode());
            inRecord.setOperateType(AccountRecordOperateType.ADD.getCode());
            inRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
            inRecord.setIsChanges(1);
            inRecord.setCtime(LocalDateTime.now());
            inRecord.setMtime(LocalDateTime.now());

            AccountRecord outRecord = new AccountRecord();
            outRecord.setUid(1L);
            outRecord.setAmount(amount);
            outRecord.setSource("transaction_deposit_crypto");
            outRecord.setLinkId((long) depositCrypto.getId());
            outRecord.setRemark("deposit.income." + depositCrypto.getSymbol());
            outRecord.setType(AccountRecordType.TRANSFER_OUT.getCode());
            outRecord.setOperateType(AccountRecordOperateType.SUBTRACT.getCode());
            outRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
            outRecord.setIsChanges(1);
            outRecord.setCtime(LocalDateTime.now());
            outRecord.setMtime(LocalDateTime.now());

            List<AccountRecord> records = new ArrayList<>();
            records.add(inRecord);
            records.add(outRecord);
            for (AccountRecord r : records) {
                accountRecordService.save(r);
            }
        } catch (Exception e) {
            throw new RuntimeException("记账失败， error=" + e.getMessage(), e);
        }
    }

    private void changeBill(TransactionDepositCrypto depositCrypto, com.spot.entity.ConfigCoinSymbol coinSymbol) {
        // exchange from token -> main token
        com.spot.entity.ConfigCoinSymbol mainSymbol = configCoinSymbolService.getByCoinSymbol(coinSymbol.getName());
        if (mainSymbol == null) {
            logger.warn("主币配置不存在，跳过换币流程: {}", coinSymbol.getName());
            return;
        }
        Integer uid = depositCrypto.getUid();
        java.math.BigDecimal amount = depositCrypto.getAmount();
        // perform swap: subtract token from user, add main token to user
        String tokenSymbol = depositCrypto.getSymbol();
        String mainToken = mainSymbol.getCoinSymbol();
        try {
            // subtract token from user's token account
            if (tokenSymbol != null) {
                LambdaQueryWrapper<Account> qw = new LambdaQueryWrapper<>();
                qw.eq(com.spot.entity.Account::getUid, uid).eq(com.spot.entity.Account::getSymbol, tokenSymbol).last("LIMIT 1 FOR UPDATE");
                com.spot.entity.Account userTokenAcc = accountMapper.selectOne(qw);
                if (userTokenAcc == null || userTokenAcc.getHotMoney() == null || userTokenAcc.getHotMoney().compareTo(amount) < 0) {
                    throw new RuntimeException("换币失败，用户代币余额不足，uid=" + uid + ", symbol=" + tokenSymbol);
                }
                userTokenAcc.setHotMoney(userTokenAcc.getHotMoney().subtract(amount));
                userTokenAcc.setMtime(LocalDateTime.now());
                accountMapper.updateById(userTokenAcc);

                AccountRecord outRecord = new AccountRecord();
                outRecord.setUid(uid != null ? uid.longValue() : null);
                outRecord.setAmount(amount);
                outRecord.setSymbol(tokenSymbol);
                outRecord.setSource("transaction_trans_symbol");
                outRecord.setLinkId((long) depositCrypto.getId());
                outRecord.setRemark("deposit.income." + depositCrypto.getSymbol());
                outRecord.setType(AccountRecordType.TRANSFER_OUT.getCode());
                outRecord.setOperateType(AccountRecordOperateType.SUBTRACT.getCode());
                outRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
                outRecord.setIsChanges(1);
                outRecord.setCtime(LocalDateTime.now());
                outRecord.setMtime(LocalDateTime.now());
                accountRecordService.save(outRecord);
            }

            // add main token to user's main token account
            if (mainToken != null) {
                LambdaQueryWrapper<com.spot.entity.Account> qw2 = new LambdaQueryWrapper<>();
                qw2.eq(com.spot.entity.Account::getUid, uid).eq(com.spot.entity.Account::getSymbol, mainToken).last("LIMIT 1 FOR UPDATE");
                com.spot.entity.Account mainAcc = accountMapper.selectOne(qw2);
                if (mainAcc == null) {
                    com.spot.entity.Account newAcc = new com.spot.entity.Account();
                    newAcc.setUid(uid.longValue());
                    newAcc.setSymbol(mainToken);
                    newAcc.setHotMoney(amount);
                    newAcc.setCtime(LocalDateTime.now());
                    newAcc.setMtime(LocalDateTime.now());
                    accountMapper.insert(newAcc);
                } else {
                    BigDecimal nowHot = mainAcc.getHotMoney() != null ? mainAcc.getHotMoney() : BigDecimal.ZERO;
                    mainAcc.setHotMoney(nowHot.add(amount));
                    mainAcc.setMtime(LocalDateTime.now());
                    accountMapper.updateById(mainAcc);
                }

                AccountRecord inRecord = new AccountRecord();
                inRecord.setUid(uid != null ? uid.longValue() : null);
                inRecord.setAmount(amount);
                inRecord.setSymbol(mainToken);
                inRecord.setSource("transaction_trans_symbol");
                inRecord.setLinkId((long) depositCrypto.getId());
                inRecord.setRemark("deposit.income." + depositCrypto.getSymbol());
                inRecord.setType(AccountRecordType.TRANSFER_IN.getCode());
                inRecord.setOperateType(AccountRecordOperateType.ADD.getCode());
                inRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
                inRecord.setIsChanges(1);
                inRecord.setCtime(LocalDateTime.now());
                inRecord.setMtime(LocalDateTime.now());
                accountRecordService.save(inRecord);
            }
        } catch (Exception e) {
            throw new RuntimeException("充值到账换币记账失败， error=" + e.getMessage(), e);
        }
    }

    private void rechargeLock(TransactionDepositCrypto depositCrypto) throws Exception {
        Integer uid = depositCrypto.getUid();

        try {
            AccountRecord r = new AccountRecord();
            r.setUid(uid != null ? uid.longValue() : null);
            r.setAmount(depositCrypto.getAmount());
            r.setSource("transaction_deposit_crypto_lock");
            r.setLinkId(1L);
            r.setRemark("deposit.lock." + depositCrypto.getSymbol());
            r.setType(AccountRecordType.INTERNAL_DEPOSIT.getCode());
            r.setOperateType(AccountRecordOperateType.FREEZE.getCode());
            r.setStatus(AccountRecordStatus.COMPLETED.getCode());
            r.setIsChanges(0);
            r.setCtime(LocalDateTime.now());
            r.setMtime(LocalDateTime.now());
            accountRecordService.save(r);
        } catch (Exception e) {
            throw new RuntimeException("锁仓记账失败， error=" + e.getMessage(), e);
        }
    }

    private void handleWithdrawSuccess(TransactionWithdrawCrypto withdrawRecord, CallBack callBack) {
        logger.info("提币交易成功, withdrawId={}, txId={}", withdrawRecord.getId(), callBack.getTxId());
        // mark completed and call updateWithdraw to perform accounting
        updateWithdraw(withdrawRecord.getId(), withdrawRecord.getSymbol(), withdrawRecord.getAddressTo(),
                callBack.getTxId(), withdrawRecord.getAmount(), 1, withdrawRecord.getRealFee(), "5");
    }

    private void handleWithdrawReject(TransactionWithdrawCrypto withdrawRecord, CallBack callBack) {
        logger.info("处理提币拒绝/失败, withdrawId={}, txId={}", withdrawRecord.getId(), callBack.getTxId());
        // try to refund
        refundWithdrawAmount(withdrawRecord, callBack.getTxId(), callBack.getStatus());
    }

    private boolean refundWithdrawAmount(TransactionWithdrawCrypto withdrawRecord, String txId, Integer status) {
        Integer uid = withdrawRecord.getUid();
        java.math.BigDecimal amount = withdrawRecord.getAmount();
        java.math.BigDecimal fee = withdrawRecord.getFee();
        java.math.BigDecimal totalAmount = amount.add(fee);

        // create a single transfer from withdraw account back to normal account
        try {
            AccountRecord outRecord = new AccountRecord();
            outRecord.setUid(uid != null ? uid.longValue() : null);
            outRecord.setAmount(totalAmount);
            outRecord.setSource("transaction_withdraw_crypto");
            outRecord.setLinkId((long) withdrawRecord.getId());
            outRecord.setRemark("withdraw.cancel.refund");
            outRecord.setType(AccountRecordType.TRANSFER_OUT.getCode());
            outRecord.setOperateType(AccountRecordOperateType.SUBTRACT.getCode());
            outRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
            outRecord.setIsChanges(1);
            outRecord.setCtime(LocalDateTime.now());
            outRecord.setMtime(LocalDateTime.now());
            accountRecordService.save(outRecord);

            AccountRecord inRecord = new AccountRecord();
            inRecord.setUid(uid != null ? uid.longValue() : null);
            inRecord.setAmount(totalAmount);
            inRecord.setSource("transaction_withdraw_crypto");
            inRecord.setLinkId((long) withdrawRecord.getId());
            inRecord.setRemark("withdraw.cancel.refund");
            inRecord.setType(AccountRecordType.TRANSFER_IN.getCode());
            inRecord.setOperateType(AccountRecordOperateType.ADD.getCode());
            inRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
            inRecord.setIsChanges(1);
            inRecord.setCtime(LocalDateTime.now());
            inRecord.setMtime(LocalDateTime.now());
            accountRecordService.save(inRecord);
        } catch (Exception e) {
            logger.warn("提币拒绝失败：账户转账失败, withdrawId={}, error={}", withdrawRecord.getId(), e.getMessage());
            return false;
        }

        // update withdraw record status
        TransactionWithdrawCrypto update = new TransactionWithdrawCrypto();
        update.setId(withdrawRecord.getId());
        update.setStatus(status);
        update.setUpTime(java.time.LocalDateTime.now());
        transactionWithdrawCryptoMapper.updateById(update);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateWithdraw(Integer transId, String symbol, String addrTo, String txid, BigDecimal amount, Integer confirm, BigDecimal realFee, String status) {
        // basic update - append history and update record; if completed, run withdrawBill
        TransactionWithdrawCrypto withdrawCrypto = transactionWithdrawCryptoMapper.selectById(transId);
        if (withdrawCrypto == null) {
            throw new IllegalArgumentException("no withdraw trans is found,transId=" + transId);
        }

        // update fields
        TransactionWithdrawCrypto update = new TransactionWithdrawCrypto();
        update.setId(transId);
        update.setTxid(txid);
        update.setConfirmations(confirm);
        if (realFee != null && realFee.compareTo(java.math.BigDecimal.ZERO) > 0) {
            update.setRealFee(realFee);
        }
        // if status == "5" and confirm >=1 mark completed
        if ("5".equals(status) && confirm != null && confirm >= 1) {
            update.setStatus(5);
            update.setUpTime(java.time.LocalDateTime.now());
            transactionWithdrawCryptoMapper.updateById(update);
            // accounting
            withdrawBill(withdrawCrypto);
        } else {
            // set paying
            update.setStatus(3); // 3 denotes paying in this simplified mapping
            update.setPayTime(java.time.LocalDateTime.now());
            transactionWithdrawCryptoMapper.updateById(update);
        }
    }

    @Override
    public void withdrawBill(TransactionWithdrawCrypto withdrawCrypto) {
        logger.info("withdrawBill running for withdrawId={}", withdrawCrypto.getId());
        Integer uid = withdrawCrypto.getUid();
        java.math.BigDecimal amount = withdrawCrypto.getAmount();
        java.math.BigDecimal fee = withdrawCrypto.getFee() != null ? withdrawCrypto.getFee() : java.math.BigDecimal.ZERO;
        // perform account updates atomically, then persist account records
        String symbol = withdrawCrypto.getSymbol();
        java.math.BigDecimal totalAmount = amount.add(fee);
        try {
            // lock user account
            LambdaQueryWrapper<com.spot.entity.Account> qw = new LambdaQueryWrapper<>();
            qw.eq(com.spot.entity.Account::getUid, uid).eq(com.spot.entity.Account::getSymbol, symbol).last("LIMIT 1 FOR UPDATE");
            com.spot.entity.Account userAcc = accountMapper.selectOne(qw);
            if (userAcc == null || userAcc.getHotMoney() == null || userAcc.getHotMoney().compareTo(totalAmount) < 0) {
                throw new RuntimeException("用户余额不足，withdrawId=" + withdrawCrypto.getId());
            }
            // deduct amount + fee from user
            userAcc.setHotMoney(userAcc.getHotMoney().subtract(totalAmount));
            userAcc.setMtime(LocalDateTime.now());
            accountMapper.updateById(userAcc);

            // add amount to system account (uid=1)
            LambdaQueryWrapper<com.spot.entity.Account> sysQw = new LambdaQueryWrapper<>();
            sysQw.eq(com.spot.entity.Account::getUid, 1L).eq(com.spot.entity.Account::getSymbol, symbol).last("LIMIT 1 FOR UPDATE");
            com.spot.entity.Account sysAcc = accountMapper.selectOne(sysQw);
            if (sysAcc == null) {
                com.spot.entity.Account newSys = new com.spot.entity.Account();
                newSys.setUid(1L);
                newSys.setSymbol(symbol);
                newSys.setHotMoney(amount.add(fee));
                newSys.setCtime(LocalDateTime.now());
                newSys.setMtime(LocalDateTime.now());
                accountMapper.insert(newSys);
            } else {
                BigDecimal nowHot = sysAcc.getHotMoney() != null ? sysAcc.getHotMoney() : BigDecimal.ZERO;
                sysAcc.setHotMoney(nowHot.add(amount.add(fee)));
                sysAcc.setMtime(LocalDateTime.now());
                accountMapper.updateById(sysAcc);
            }

            // create account records: user out amount, user out fee, system in amount, system in fee
            AccountRecord userOut = new AccountRecord();
            userOut.setUid(uid != null ? uid.longValue() : null);
            userOut.setAmount(amount);
            userOut.setSymbol(symbol);
            userOut.setSource("transaction_withdraw_crypto");
            userOut.setLinkId((long) withdrawCrypto.getId());
            userOut.setRemark("withdraw.succ." + symbol);
            userOut.setType(AccountRecordType.WITHDRAW_PASS.getCode());
            userOut.setOperateType(AccountRecordOperateType.SUBTRACT.getCode());
            userOut.setStatus(AccountRecordStatus.COMPLETED.getCode());
            userOut.setIsChanges(1);
            userOut.setCtime(LocalDateTime.now());
            userOut.setMtime(LocalDateTime.now());
            accountRecordService.save(userOut);

            AccountRecord userFeeOut = new AccountRecord();
            userFeeOut.setUid(uid != null ? uid.longValue() : null);
            userFeeOut.setAmount(fee);
            userFeeOut.setSymbol(symbol);
            userFeeOut.setSource("transaction_withdraw_crypto");
            userFeeOut.setLinkId((long) withdrawCrypto.getId());
            userFeeOut.setRemark("withdraw.succ.fee." + symbol);
            userFeeOut.setType(AccountRecordType.FEE.getCode());
            userFeeOut.setOperateType(AccountRecordOperateType.SUBTRACT.getCode());
            userFeeOut.setStatus(AccountRecordStatus.COMPLETED.getCode());
            userFeeOut.setIsChanges(1);
            userFeeOut.setCtime(LocalDateTime.now());
            userFeeOut.setMtime(LocalDateTime.now());
            accountRecordService.save(userFeeOut);

            AccountRecord sysIn = new AccountRecord();
            sysIn.setUid(1L);
            sysIn.setAmount(amount);
            sysIn.setSymbol(symbol);
            sysIn.setSource("transaction_withdraw_crypto");
            sysIn.setLinkId((long) withdrawCrypto.getId());
            sysIn.setRemark("withdraw.succ." + symbol);
            sysIn.setType(AccountRecordType.TRANSFER_IN.getCode());
            sysIn.setOperateType(AccountRecordOperateType.ADD.getCode());
            sysIn.setStatus(AccountRecordStatus.COMPLETED.getCode());
            sysIn.setIsChanges(1);
            sysIn.setCtime(LocalDateTime.now());
            sysIn.setMtime(LocalDateTime.now());
            accountRecordService.save(sysIn);

            AccountRecord sysFeeIn = new AccountRecord();
            sysFeeIn.setUid(1L);
            sysFeeIn.setAmount(fee);
            sysFeeIn.setSymbol(symbol);
            sysFeeIn.setSource("transaction_withdraw_crypto");
            sysFeeIn.setLinkId((long) withdrawCrypto.getId());
            sysFeeIn.setRemark("withdraw.succ.fee." + symbol);
            sysFeeIn.setType(AccountRecordType.FEE.getCode());
            sysFeeIn.setOperateType(AccountRecordOperateType.ADD.getCode());
            sysFeeIn.setStatus(AccountRecordStatus.COMPLETED.getCode());
            sysFeeIn.setIsChanges(1);
            sysFeeIn.setCtime(LocalDateTime.now());
            sysFeeIn.setMtime(LocalDateTime.now());
            accountRecordService.save(sysFeeIn);

            // optional: handle realFee ledger record (platform expense) without balance change
            if (withdrawCrypto.getRealFee() != null && withdrawCrypto.getRealFee().compareTo(java.math.BigDecimal.ZERO) > 0) {
                AccountRecord platformExpense = new AccountRecord();
                platformExpense.setUid(1L);
                platformExpense.setAmount(withdrawCrypto.getRealFee());
                platformExpense.setSymbol(symbol);
                platformExpense.setSource("transaction_withdraw_crypto");
                platformExpense.setLinkId((long) withdrawCrypto.getId());
                platformExpense.setRemark("withdraw.succ.expendfee." + symbol);
                platformExpense.setType(AccountRecordType.FEE.getCode());
                platformExpense.setOperateType(AccountRecordOperateType.SUBTRACT.getCode());
                platformExpense.setStatus(AccountRecordStatus.COMPLETED.getCode());
                platformExpense.setIsChanges(0);
                platformExpense.setCtime(LocalDateTime.now());
                platformExpense.setMtime(LocalDateTime.now());
                accountRecordService.save(platformExpense);
            }

        } catch (Exception e) {
            throw new RuntimeException("记账失败， withdrawId=" + withdrawCrypto.getId() + ", error=" + e.getMessage(), e);
        }
    }

    /**
     * 处理充值回调
     */
    private void handleDepositCallback(CallBack callBack) {
        try {
            // 1. 检查是否已处理过
            java.util.List<TransactionDepositCrypto> exists = transactionDepositCryptoMapper.selectList(
                    new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TransactionDepositCrypto>()
                            .eq(TransactionDepositCrypto::getTxid, callBack.getTxId())
                            .eq(TransactionDepositCrypto::getAddressTo, callBack.getAddress())
            );
            if (exists != null && !exists.isEmpty()) {
                logger.info("充值记录已存在，跳过处理, txId={}", callBack.getTxId());
                return;
            }

            // 2. 获取币种和主网信息
            com.spot.entity.ConfigCoinSymbol coinSymbol = configCoinSymbolService.getCoinSymbolByContractAddress(callBack.getCoinType());
            if (coinSymbol == null) {
                logger.error("币种配置不存在, coinType={}, txId={}", callBack.getCoinType(), callBack.getTxId());
                return;
            }

            // 适配新服务查主网：通过 MainnetService
            com.spot.entity.MainnetCoin mainnet = mainnetService.findByCoinAndBaseCoin(coinSymbol.getCoinSymbol(), getBaseToken(callBack.getMainCoinType()));
            if (mainnet == null) {
                logger.error("主网配置不存在, coinName={}, baseToken={}, txId={}",
                        coinSymbol.getCoinSymbol(), getBaseToken(callBack.getMainCoinType()), callBack.getTxId());
                return;
            }

            // 3. 查找用户充值地址
            UserDepositAddr depositAddr = findUserDepositAddr(callBack.getAddress());
            if (depositAddr == null) {
                logger.warn("用户充值地址不存在, address={}, txId={}", callBack.getAddress(), callBack.getTxId());
                return;
            }

            // 4. 计算实际金额并验证
            BigDecimal actualAmount = calculateActualAmount(callBack.getAmount(), callBack.getDecimals());
            if (!validateDepositAmount(actualAmount, coinSymbol, callBack.getTxId())) {
                return;
            }

            // 5. 保存充值记录并上账
            this.saveOrUpdateDeposit(coinSymbol.getName(), callBack.getAddress(), callBack.getTxId(),
                    actualAmount, mainnet.getMainnet(), depositAddr);

        } catch (Exception e) {
            logger.error("处理充值回调异常, txId={}, error={}", callBack.getTxId(), e.getMessage(), e);
        }
    }

    /**
     * 处理提币回调
     */
    private void handleWithdrawCallback(CallBack callBack) {
        try {
            logger.info("开始处理提币回调, businessId={}, status={}", callBack.getBusinessId(), callBack.getStatus());
            TransactionWithdrawCrypto withdrawRecord = transactionWithdrawCryptoMapper.selectById(Integer.parseInt(callBack.getBusinessId()));
            if (withdrawRecord == null) {
                logger.error("提币记录不存在, businessId={}", callBack.getBusinessId());
                return;
            }

            if (callBack.getStatus() == 3) {
                // 成功
                handleWithdrawSuccess(withdrawRecord, callBack);
            } else if (callBack.getStatus() == 2 || callBack.getStatus() == 4) {
                handleWithdrawReject(withdrawRecord, callBack);
            }
        } catch (Exception e) {
            logger.error("处理提币回调异常, businessId={}, txId={}, error={}",
                    callBack.getBusinessId(), callBack.getTxId(), e.getMessage(), e);
        }
    }

    /**
     * 验证Udun回调签名
     */
    private boolean verifyUdunSign(String body, String nonce, String timestamp, String sign) {
        try {
            String merchantKey = properties.getMerchantKey();
            if (StringUtils.isBlank(merchantKey)) {
                logger.error("Udun merchantKey配置为空");
                return false;
            }

            // 生成签名字符串：body + merchantKey + nonce + timestamp
            String signString = body + merchantKey + nonce + timestamp;
            // MD5加密并转小写
            String calculatedSign = DigestUtils.md5Hex(signString).toLowerCase();

            // 比较签名
            boolean isValid = calculatedSign.equals(sign);

            if (isValid) {
                logger.info("Udun回调验签成功: timestamp={}, nonce={}", timestamp, nonce);
            } else {
                logger.info("Udun回调验签失败: timestamp={}, nonce={}, 计算签名={}, 传入签名={}",
                        timestamp, nonce, calculatedSign, sign);
            }

            return isValid;
        } catch (Exception e) {
            logger.error("Udun回调验签异常", e);
            return false;
        }
    }
}

