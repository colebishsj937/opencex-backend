package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.Kline;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * K线数据Mapper（spot-ws）
 */
@Mapper
public interface KlineMapper extends BaseMapper<Kline> {
    
    /**
     * 查询指定周期和时间范围的K线数据
     * @param tableName 表名（如：kline_btcusdt）
     * @param period 周期
     * @param startTime 开始时间
     * @param endTime 结束时间
     * @param limit 限制条数
     * @return K线数据列表
     */
    List<Kline> selectByPeriodAndTimeRange(
            @Param("tableName") String tableName,
            @Param("period") String period,
            @Param("startTime") Long startTime,
            @Param("endTime") Long endTime,
            @Param("limit") Integer limit
    );
    
    /**
     * 查询最近的K线数据
     * @param tableName 表名
     * @param period 周期
     * @param limit 限制条数
     * @return K线数据列表
     */
    List<Kline> selectRecentKlines(
            @Param("tableName") String tableName,
            @Param("period") String period,
            @Param("limit") Integer limit
    );
}

