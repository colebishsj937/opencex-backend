package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.ExOrder;
import com.spot.mapper.ExOrderMapper;
import com.spot.service.ExOrderService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 交易所订单 Service 实现类
 */
@Service
public class ExOrderServiceImpl extends ServiceImpl<ExOrderMapper, ExOrder> implements ExOrderService {

    @Override
    public List<ExOrder> getOrdersBySymbolAndStatuses(String symbol, List<Integer> statuses) {
        return baseMapper.selectList(
                new LambdaQueryWrapper<ExOrder>()
                        .eq(ExOrder::getSymbol, symbol)
                        .in(ExOrder::getStatus, statuses)
                        .orderByAsc(ExOrder::getCtime)
        );
    }
}
