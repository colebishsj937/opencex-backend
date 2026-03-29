package com.spot.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.CurrencyCoin;
import com.spot.mapper.CurrencyCoinMapper;
import com.spot.service.CurrencyCoinService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 法币表服务实现类
 */
@Service
public class CurrencyCoinServiceImpl extends ServiceImpl<CurrencyCoinMapper, CurrencyCoin> implements CurrencyCoinService {

    @Override
    public List<CurrencyCoin> getAllCurrencyCoin() {
        return list();
    }
}
