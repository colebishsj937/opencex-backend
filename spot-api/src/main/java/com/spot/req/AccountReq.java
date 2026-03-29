package com.spot.req;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class AccountReq {
    private String coinSymbol;
    private String transferType;
    private String from;
    private String to;
    private String amount;
    private String time;
}


