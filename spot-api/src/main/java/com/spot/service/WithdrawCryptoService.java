package com.spot.service;

import com.spot.entity.TransactionWithdrawCrypto;

public interface WithdrawCryptoService {
    boolean withdraw(TransactionWithdrawCrypto withdrawCrypto, String originSymbol) throws Exception;
}


