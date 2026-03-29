package com.spot.req;

import lombok.Data;

import javax.validation.constraints.NotNull;

/**
 * 撤单请求
 */
@Data
public class CancelOrderReq {

    /**
     * 订单ID
     */
    @NotNull(message = "订单ID不能为空")
    private Long orderId;
}
