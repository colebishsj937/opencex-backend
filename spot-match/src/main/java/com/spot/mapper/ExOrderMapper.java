package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.ExOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 交易所订单 Mapper 接口
 */
@Mapper
public interface ExOrderMapper extends BaseMapper<ExOrder> {
}
