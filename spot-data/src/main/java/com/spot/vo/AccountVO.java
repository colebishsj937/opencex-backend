package com.spot.vo;

import lombok.Data;

/**
 * 账户视图对象
 * 
 * @author system
 * @date 2026-01-20
 */
@Data
public class AccountVO {

    /**
     * ID
     */
    private Long id;

    /**
     * 用户ID
     */
    private Long uid;

    /**
     * 币种
     */
    private String symbol;

    /**
     * 可用余额
     */
    private java.math.BigDecimal available;

    /**
     * 冻结余额
     */
    private java.math.BigDecimal frozen;
}

