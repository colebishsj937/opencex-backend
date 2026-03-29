package com.spot.resp;

import com.spot.dto.mq.OrderMessage;
import lombok.Data;

import java.io.Serializable;

/**
 * 创建订单响应
 */
@Data
public class CreateOrderResp implements Serializable {

    /**
     * 订单ID
     */
    private Long orderId;

    /**
     * 交易对
     */
    private String symbol;

    /**
     * 买卖方向
     */
    private String side;

    /**
     * 订单类型
     */
    private Integer type;

    /**
     * 订单状态
     */
    private Integer status;

    /**
     * OrderMessage（用于发送MQ，不序列化到响应中）
     */
    private transient OrderMessage orderMessage;
}
