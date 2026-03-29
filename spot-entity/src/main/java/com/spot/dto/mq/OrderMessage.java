package com.spot.dto.mq;

import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * <p>
 * 订单消息DTO - 与ExOrder字段完全一致，仅接受状态0和5的排队订单
 * </p>
 *
 * @author system
 * @since 2026-01-20
 */
@Data
public class OrderMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 订单ID
     */
    private Long id;

    /**
     * 用户ID
     */
    private Integer userId;

    /**
     * 交易对
     */
    private String symbol;

    /**
     * 买卖方向：BUY/SELL
     */
    private String side;

    /**
     * 限价单挂单价格
     */
    private BigDecimal price;

    /**
     * 挂单总数量
     */
    private BigDecimal volume;

    /**
     * 挂单手续费率
     */
    private Double feeRateMaker;

    /**
     * 吃单手续费率
     */
    private Double feeRateTaker;

    /**
     * 手续费
     */
    private BigDecimal fee;

    /**
     * 支付手续费币种折扣，0为关闭该币种支付手续费
     */
    private Double feeCoinRate;

    /**
     * 成交数量
     */
    private BigDecimal dealVolume;

    /**
     * 已成交金额
     */
    private BigDecimal dealMoney;

    /**
     * 成交均价
     */
    private BigDecimal avgPrice;

    /**
     * 订单状态：只接受 0-init, 5-pending_cancel
     */
    private Integer status;

    /**
     * 委托类型：1 limit，2 market，3 stop
     */
    private Integer type;

    /**
     * 创建时间
     */
    private LocalDateTime ctime;

    /**
     * 更新时间
     */
    private LocalDateTime mtime;

    /**
     * 订单来源：1web，2app，3api
     */
    private Integer source;

    /**
     * 订单类型1:常规订单，2 杠杆订单
     */
    private Integer orderType;

    /**
     * 退回数量（当剩余数量过小时记录的退回给用户的数量）
     */
    private BigDecimal refundVolume = BigDecimal.ZERO;

    /**
     * 消息时间戳（扩展字段）
     */
    private Long timestamp;

    /**
     * 消息ID（扩展字段，用于幂等性检查）
     */
    private String messageId;
}
