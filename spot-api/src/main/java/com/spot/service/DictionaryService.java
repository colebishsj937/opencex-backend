package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.Dictionary;

/**
 * 字典表服务接口
 */
public interface DictionaryService extends IService<Dictionary> {
    /**
     * 根据编码查询配置值
     *
     * @param code 编码（配置键）
     * @return 配置值
     */
    String getValueByCode(String code);

    /**
     * 根据编码查询字典对象
     *
     * @param code 编码（配置键）
     * @return 字典对象
     */
    Dictionary getByCode(String code);
}
