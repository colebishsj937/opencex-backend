package com.spot.req;

import lombok.Data;
import java.io.Serializable;
import java.math.BigDecimal;

@Data
public class TransferReq implements Serializable {
    /**
     * 手机号或者邮箱
     */
    private String address;
    /**
     * uid
     */
    private Integer toUid;

    /**
     * 币种
     */
    private String symbol;
    /**
     * 金额
     */
    private BigDecimal amount;

    private String emailCode;

    private String googleCode;
}


