package com.spot.dto.mq;

import com.spot.entity.ExOrder;
import com.spot.utils.TimeUtils;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 撮合交易结果DTO
 */
@Data
public class TradeResult implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 是否撮合成功
     */
    private boolean matched = false;

    /**
     * 是否为撤单操作
     */
    private boolean canceled = false;

    /**
     * 吃单订单（新进入的订单）
     */
    private ExOrder takerOrder;

    /**
     * 被撮合的挂单订单（新匹配引擎只会成交一次，所以只需要一个maker订单）
     */
    private ExOrder makerOrder;

    /**
     * 成交记录（新匹配引擎只会成交一次，所以只需要一条成交记录）
     */
    private TradeRecord tradeRecord;

    /**
     * 是否完全成交
     */
    private boolean fullyFilled = false;

    /**
     * 撮合时间
     */
    private LocalDateTime matchTime;

    /**
     * 消息ID（用于幂等处理）
     */
    private String messageId;

    /**
     * 创建撤单结果
     */
    public static TradeResult createCancelResult(ExOrder canceledOrder) {
        TradeResult result = new TradeResult();
        result.canceled = true;
        result.matched = false;
        result.takerOrder = canceledOrder;
        result.matchTime = TimeUtils.now();
        return result;
    }

}
