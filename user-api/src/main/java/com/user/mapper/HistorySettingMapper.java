package com.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.user.entity.HistorySetting;
import org.apache.ibatis.annotations.Mapper;

/**
 * 安全设置历史表Mapper接口
 */
@Mapper
public interface HistorySettingMapper extends BaseMapper<HistorySetting> {
}

