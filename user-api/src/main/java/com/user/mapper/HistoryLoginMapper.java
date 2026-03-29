package com.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.user.entity.HistoryLogin;
import org.apache.ibatis.annotations.Mapper;

/**
 * 登录历史表Mapper接口
 */
@Mapper
public interface HistoryLoginMapper extends BaseMapper<HistoryLogin> {
}

