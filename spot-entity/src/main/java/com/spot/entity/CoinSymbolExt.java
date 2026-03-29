package com.spot.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 币种扩展信息表
 * text字段（short_name、long_name、introduction）保存JSON格式的多语言数据
 */
@Data
@TableName("coin_symbol_ext")
public class CoinSymbolExt implements Serializable {
    
    @Serial
    private static final long serialVersionUID = 1L;
    
    /**
     * 主键ID
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    
    /**
     * 币种id
     */
    private Long coinId;
    
    /**
     * 币种简称:例如比特币
     * text类型，保存JSON格式的多语言数据
     */
    private String shortName;
    
    /**
     * 币种全称:例如bitcoin
     * text类型，保存JSON格式的多语言数据
     */
    private String longName;
    
    /**
     * 币种名称 与币种表对应 例如:BTC
     */
    private String coinSymbol;
    
    /**
     * 总量(对应文档总供应量)
     */
    private String totalAmount;
    
    /**
     * 发行时间
     */
    private LocalDateTime publishTime;
    
    /**
     * 发行总量
     */
    private BigDecimal publishAmount;
    
    /**
     * 流通总量
     */
    private BigDecimal currencyAmount;
    
    /**
     * 官网地址
     */
    private String officialUrl;
    
    /**
     * 区块链查询地址
     */
    private String blockchainUrl;
    
    /**
     * 简介
     * text类型，保存JSON格式的多语言数据
     */
    private String introduction;
    
    /**
     * 创建时间
     */
    private LocalDateTime ctime;
    
    /**
     * 修改时间
     */
    private LocalDateTime mtime;
    
    /**
     * 市值
     */
    private BigDecimal marketValue;
    
    /**
     * 最高价
     */
    private BigDecimal highestPrice;
    
    /**
     * 最低价
     */
    private BigDecimal lowestPrice;
    
    /**
     * 区块链浏览器
     */
    private String blockchainBrowser;
}
