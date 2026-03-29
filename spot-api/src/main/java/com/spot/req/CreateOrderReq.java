package com.spot.req;

import lombok.Data;

import javax.validation.constraints.NotBlank;
import javax.validation.constraints.NotNull;
import java.math.BigDecimal;

/**
 * 创建订单请求
 */
@Data
public class CreateOrderReq {

    /**
     * 交易对符号（如：BTCUSDT）
     */
    @NotBlank(message = "交易对不能为空")
    private String symbol;

    /**
     * 买卖方向：BUY/SELL
     */
    @NotBlank(message = "买卖方向不能为空")
    private String side;

    /**
     * 订单类型：1-限价单，2-市价单
     */
    @NotNull(message = "订单类型不能为空")
    private Integer type;

    /**
     * 价格（限价单必填，市价单可为空）
     */
    private BigDecimal price;

    /**
     * 数量
     */
    @NotNull(message = "数量不能为空")
    private BigDecimal volume;

    /**
     * 订单来源：1-web，2-app，3-api
     */
    private Integer source;

    /**
     * 订单类型：1-常规订单，2-杠杆订单
     */
    private Integer orderType;
}
