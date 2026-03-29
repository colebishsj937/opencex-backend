package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.ExOrder;

/**
 * 交易所订单 Service 接口
 */
public interface ExOrderService extends IService<ExOrder> {

    /**
     * 处理超时初始化订单撤单
     * 将订单状态更新为 PENDING_CANCEL(5)，并发送撤单消息到MQ
     *
     * @param order 订单信息
     * @return 处理结果，true表示成功，false表示失败
     */
    boolean cancelTimeoutInitOrder(ExOrder order);
}
