package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.Kline;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * K线数据Mapper
 * 注意：表名是动态的，需要在XML中使用${tableName}
 */
@Mapper
public interface KlineMapper extends BaseMapper<Kline> {
    
    /**
     * 查询指定表的K线数据
     * @param tableName 表名（如：kline_btcusdt）
     * @param period 周期
     * @param beginTime 开始时间
     * @return K线数据
     */
    Kline selectByPeriodAndBeginTime(
            @Param("tableName") String tableName,
            @Param("period") String period,
            @Param("beginTime") Long beginTime
    );
    
    /**
     * 插入K线数据
     * @param tableName 表名
     * @param kline K线数据
     * @return 影响行数
     */
    int insertKline(@Param("tableName") String tableName, @Param("kline") Kline kline);
    
    /**
     * 更新K线数据
     * @param tableName 表名
     * @param kline K线数据
     * @return 影响行数
     */
    int updateKline(@Param("tableName") String tableName, @Param("kline") Kline kline);
    
    /**
     * 检查表是否存在
     * @param tableName 表名
     * @return 表数量（存在为1，不存在为0）
     */
    int checkTableExists(@Param("tableName") String tableName);
    
    /**
     * 创建K线表
     * @param tableName 表名
     * @return 影响行数
     */
    int createKlineTable(@Param("tableName") String tableName);
    
    /**
     * 批量查询K线数据（用于时间范围查询）
     * @param tableName 表名
     * @param period 周期
     * @param beginTimes 开始时间列表
     * @return K线数据列表
     */
    List<Kline> selectByBeginTimes(
            @Param("tableName") String tableName,
            @Param("period") String period,
            @Param("beginTimes") List<Long> beginTimes
    );
    
    /**
     * 批量插入K线数据
     * @param tableName 表名
     * @param klines K线数据列表
     * @return 影响行数
     */
    int batchInsertKline(@Param("tableName") String tableName, @Param("klines") List<Kline> klines);
    
    /**
     * 查询指定周期和时间范围的K线数据
     * @param tableName 表名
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
}

