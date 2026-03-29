package com.spot.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.ExTrade;
import com.spot.mapper.ExTradeMapper;
import com.spot.service.ExTradeService;
import org.springframework.stereotype.Service;

/**
 * 交易所成交记录 Service 实现类
 */
@Service
public class ExTradeServiceImpl extends ServiceImpl<ExTradeMapper, ExTrade> implements ExTradeService {
}
