package com.spot.resp;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

@Data
public class AccountWithdrawResp implements Serializable {
    private String applyTime;
    private Long applyTimeTime;
    private BigDecimal amount;
    private String coinSymbol;
    private String address;
    private String label;
}


