package com.spot.service;

import com.spot.entity.AccountRecord;

import java.util.List;

public interface BillingService {
    boolean transfer(AccountRecord record, int scene);
    boolean batchTransfer(List<AccountRecord> records, int scene);
}