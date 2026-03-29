package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.MainnetCoin;
import org.apache.ibatis.annotations.Mapper;

/**
 * 主网币种 Mapper
 */
@Mapper
public interface MainnetCoinMapper extends BaseMapper<MainnetCoin> {
}

