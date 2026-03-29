package com.spot.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 币种配置实体类
 */
@Data
@TableName("config_coin_symbol")
public class ConfigCoinSymbol {
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Integer id;

    /**
     * 币种符号
     */
    private String coinSymbol;

    /**
     * 合约精度
     */
    private Integer contractPrecision;

    /**
     * 显示精度
     */
    private Integer showPrecision;

    /**
     * 是否计价币
     */
    private Integer isQuote;

    /**
     * 是否开放
     */
    private Integer isOpen;

    /**
     * 是否开放充值
     */
    private Integer depositOpen;

    /**
     * 是否开放提现
     */
    private Integer withdrawOpen;

    /**
     * 充值到账确认数
     */
    private Integer depositConfirm;

    /**
     * 最大提现金额
     */
    private BigDecimal withdrawMax;

    /**
     * 最小提现金额
     */
    private BigDecimal withdrawMin;

    /**
     * 每日最大提现金额
     */
    private BigDecimal withdrawMaxDay;

    /**
     * 每日最大提现金额（未认证）
     */
    private BigDecimal withdrawMaxDayNoAuth;

    /**
     * 图标
     */
    private String icon;

    /**
     * 排序
     */
    private Integer sort;

    /**
     * 创建时间
     */
    private LocalDateTime ctime;

    /**
     * 更新时间
     */
    private LocalDateTime mtime;

    /**
     * 场外是否出现 0不出现，1出现
     */
    private Integer otcOpen;

    /**
     * 前台展示名称
     */
    private String name;

    /**
     * 币种资产类型；例如：mex属于eth资产；lyb属于xas资产；主链币，资产类型就是本身；
     */
    private String tokenBase;

    /**
     * 币种标签   减半 热门 上新 主流
     */
    private String coinTag;

    /**
     * 多主链类型（从链上账会上到主链业务层账户中）  0 无状态  1：主  2：从
     */
    private Integer mainChainType;

    /**
     * tag类型: 0：无tag     1:有tag非必填     2：有tag且必填
     */
    private Integer tagType;
}
