package com.spot.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.spot.entity.ConfigSymbol;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 币种配置Mapper（spot-ws）
 */
@Mapper
public interface ConfigSymbolMapper extends BaseMapper<ConfigSymbol> {
    
    /**
     * 查询所有开启且非自定义的交易对
     * @return 交易对列表
     */
    @Select("SELECT id, symbol FROM config_symbol WHERE is_open = 1 AND customize = 2 ORDER BY id")
    List<ConfigSymbol> selectActiveSymbols();
    
    /**
     * 根据symbol查询
     * @param symbol 交易对符号
     * @return 配置信息
     */
    @Select("SELECT * FROM config_symbol WHERE symbol = #{symbol}")
    ConfigSymbol selectBySymbol(@Param("symbol") String symbol);
    
    /**
     * 查询所有开启币种的精度配置
     * @return 精度配置列表
     */
    @Select("SELECT symbol, depth0_pre, depth1_pre, depth2_pre FROM config_symbol WHERE is_open = 1")
    List<Map<String, Object>> selectOpenSymbolsPrecision();
}

