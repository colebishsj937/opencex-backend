package com.spot.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 主网币种实体类
 */
@Data
@TableName("mainnet_coin")
public class MainnetCoin {
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 主网名称
     */
    private String mainnet;

    /**
     * 币种类型
     */
    private String coinType;

    /**
     * 上级网络
     */
    private String mainCoinType;

    /**
     * 合约地址
     */
    private String contractAddress;

    /**
     * 币种符号
     */
    private String coinSymbol;

    /**
     * 是否开放充值
     */
    private Integer depositOpen;

    /**
     * 是否开放提现
     */
    private Integer withdrawOpen;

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
     * 提现手续费
     */
    private BigDecimal withdrawFee;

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
}
