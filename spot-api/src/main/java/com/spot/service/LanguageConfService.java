package com.spot.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.spot.entity.LanguageConf;

import java.util.List;

/**
 * 三端多语言配置表服务接口
 */
public interface LanguageConfService extends IService<LanguageConf> {

    /**
     * 根据类型和状态查询语言配置列表
     *
     * @param type   类型：1:WEB 2:APP 3:服务端 4:管理后台，null表示查询所有类型
     * @param status 状态：1开启，0关闭，null表示查询所有状态
     * @return 语言配置列表
     */
    List<LanguageConf> selectByParms(Integer type, Integer status);
}
