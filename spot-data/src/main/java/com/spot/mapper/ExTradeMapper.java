package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.ExTrade;
import org.apache.ibatis.annotations.Mapper;

/**
 * 交易所成交记录 Mapper接口
 */
@Mapper
public interface ExTradeMapper extends BaseMapper<ExTrade> {
}
