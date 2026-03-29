package com.spot.service;

import com.spot.entity.TransactionDepositCrypto;
import com.spot.entity.TransactionWithdrawCrypto;
import com.spot.entity.UserDepositAddr;
import com.spot.req.CallbackReq;

import java.math.BigDecimal;

/**
 * 回调服务接口
 * Created by nob.
 */
public interface CallbackService {

    void updateWithdraw(Integer transId, String symbol, String addrTo, String txid, BigDecimal amount, Integer confirm, BigDecimal realFee, String status);

    TransactionDepositCrypto saveOrUpdateDeposit(String symbol, String addrTo, String txid, BigDecimal amount, String mainnet, UserDepositAddr depositAddr);

    void withdrawBill(TransactionWithdrawCrypto withdrawCrypto);

    void tradeCallback(CallbackReq req);
}


