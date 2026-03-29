package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.LanguageConf;
import com.spot.mapper.LanguageConfMapper;
import com.spot.service.LanguageConfService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 三端多语言配置表服务实现类
 */
@Service
public class LanguageConfServiceImpl extends ServiceImpl<LanguageConfMapper, LanguageConf> implements LanguageConfService {

    @Override
    public List<LanguageConf> selectByParms(Integer type, Integer status) {
        LambdaQueryWrapper<LanguageConf> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(type != null, LanguageConf::getType, type);
        queryWrapper.eq(status != null, LanguageConf::getStatus, status);
        queryWrapper.orderByAsc(LanguageConf::getSort);
        return list(queryWrapper);
    }
}
