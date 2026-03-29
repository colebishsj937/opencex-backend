package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.CoinSymbolExt;
import org.apache.ibatis.annotations.Mapper;

/**
 * 币种扩展信息 Mapper 接口
 */
@Mapper
public interface CoinSymbolExtMapper extends BaseMapper<CoinSymbolExt> {
}
