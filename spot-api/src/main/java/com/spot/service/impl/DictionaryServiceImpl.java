package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.Dictionary;
import com.spot.mapper.DictionaryMapper;
import com.spot.service.DictionaryService;
import com.spot.utils.Constant;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;

/**
 * 字典表服务实现类
 */
@Service
public class DictionaryServiceImpl extends ServiceImpl<DictionaryMapper, Dictionary> implements DictionaryService {

    @Override
    public String getValueByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }

        // 先从缓存获取
        String cachedValue = Constant.CONFIG_KV_STORE_CACHE.getIfPresent(code);
        if (StringUtils.isNotBlank(cachedValue)) {
            return cachedValue;
        }

        // 缓存未命中，从数据库查询
        Dictionary dictionary = getByCode(code);
        if (dictionary != null && StringUtils.isNotBlank(dictionary.getValue())) {
            String value = dictionary.getValue();
            // 写入缓存
            Constant.CONFIG_KV_STORE_CACHE.put(code, value);
            return value;
        }

        return null;
    }

    @Override
    public Dictionary getByCode(String code) {
        if (StringUtils.isBlank(code)) {
            return null;
        }

        LambdaQueryWrapper<Dictionary> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Dictionary::getCode, code);
        queryWrapper.last(" LIMIT 1");
        return getOne(queryWrapper);
    }
}
