package com.spot.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 法币表实体类
 */
@Data
@TableName("currency_coin")
public class CurrencyCoin {
    
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;
    
    /**
     * 法币名称
     */
    private String currency;
    
    /**
     * 法币符号（¥）
     */
    private String symbol;
    
    /**
     * 当前usdt汇率
     */
    private BigDecimal rate;
    
    /**
     * 精度
     */
    private Integer coinPrecision;
    
    /**
     * 创建时间
     */
    private LocalDateTime ctime;
    
    /**
     * 更新时间
     */
    private LocalDateTime mtime;
}
