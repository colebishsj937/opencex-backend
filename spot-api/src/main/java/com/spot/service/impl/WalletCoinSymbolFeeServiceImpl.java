package com.spot.service.impl;

import com.spot.service.WalletCoinSymbolFeeService;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

@Service
public class WalletCoinSymbolFeeServiceImpl implements WalletCoinSymbolFeeService {
    @Override
    public Map<String, BigDecimal> getWithdrawFeeV2(String name, String baseToken) {
        Map<String, BigDecimal> m = new HashMap<>();
        m.put("defaultFee", new BigDecimal("0.0005"));
        return m;
    }
}


