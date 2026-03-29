package com.spot.service;

import com.spot.entity.TransactionWithdrawCrypto;

public interface TransactionWithdrawCryptoService {
    TransactionWithdrawCrypto getById(Integer id);
    void updateById(TransactionWithdrawCrypto withdrawCrypto);
}


