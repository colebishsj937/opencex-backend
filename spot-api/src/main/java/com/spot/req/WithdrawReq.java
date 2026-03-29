package com.spot.req;

import lombok.Data;

@Data
public class WithdrawReq {
    private String symbol;
    private String addressId;
    private String amount;
    private String smsAuthCode;
    private String mainnet;
    private String emailCode;
    private String googleCode;
}


