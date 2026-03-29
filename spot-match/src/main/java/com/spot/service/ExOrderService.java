package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.ExOrder;

import java.util.List;

/**
 * 交易所订单 Service 接口
 */
public interface ExOrderService extends IService<ExOrder> {

    /**
     * 根据交易对和多个状态查询订单列表
     *
     * @param symbol   交易对
     * @param statuses 状态列表
     * @return 订单列表
     */
    List<ExOrder> getOrdersBySymbolAndStatuses(String symbol, List<Integer> statuses);
}
