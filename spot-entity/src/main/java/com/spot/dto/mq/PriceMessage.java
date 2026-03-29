package com.spot.dto.mq;

import com.spot.utils.TimeUtils;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格消息DTO - 用于接收价格更新MQ消息
 */
@Data
public class PriceMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 交易对
     */
    private String symbol;

    /**
     * 最新价格
     */
    private BigDecimal price;

    /**
     * 价格更新时间戳
     */
    private Long timestamp;

    public PriceMessage() {
    }

    public PriceMessage(String symbol, BigDecimal price) {
        this.symbol = symbol;
        this.price = price;
        this.timestamp = TimeUtils.currentUtcTimestamp();
    }

    public PriceMessage(String symbol, BigDecimal price, Long timestamp) {
        this.symbol = symbol;
        this.price = price;
        this.timestamp = timestamp;
    }

    @Override
    public String toString() {
        return "PriceMessage{" +
                "symbol='" + symbol + '\'' +
                ", price=" + price +
                ", timestamp=" + timestamp +
                '}';
    }
}
