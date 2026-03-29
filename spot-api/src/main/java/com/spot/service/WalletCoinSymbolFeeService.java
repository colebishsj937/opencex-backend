package com.spot.service;

import java.math.BigDecimal;
import java.util.Map;

public interface WalletCoinSymbolFeeService {
    Map<String, BigDecimal> getWithdrawFeeV2(String name, String baseToken);
}


