package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.dto.mq.OrderMessage;
import com.spot.entity.ExOrder;
import com.spot.req.CreateOrderReq;
import com.spot.resp.CreateOrderResp;

/**
 * 订单服务接口
 */
public interface OrderService extends IService<ExOrder> {

    /**
     * 创建订单
     *
     * @param req 创建订单请求
     * @param userId 用户ID
     * @return OrderMessage（用于发送MQ）
     */
    OrderMessage createOrder(CreateOrderReq req, Long userId);

    /**
     * 撤单
     *
     * @param orderId 订单ID
     * @param userId 用户ID
     * @return OrderMessage（用于发送MQ）
     */
    OrderMessage cancelOrder(Long orderId, Long userId);

    /**
     * 发送MQ消息（事务外调用）
     *
     * @param orderMessage 订单消息
     */
    void sendMqMessage(OrderMessage orderMessage);
}
