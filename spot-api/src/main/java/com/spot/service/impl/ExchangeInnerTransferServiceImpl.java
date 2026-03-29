package com.spot.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.ExchangeInnerTransfer;
import com.spot.mapper.ExchangeInnerTransferMapper;
import com.spot.service.ExchangeInnerTransferService;
import org.springframework.stereotype.Service;

/**
 * 内部转账 Service 实现类
 */
@Service
public class ExchangeInnerTransferServiceImpl extends ServiceImpl<ExchangeInnerTransferMapper, ExchangeInnerTransfer> implements ExchangeInnerTransferService {
}
