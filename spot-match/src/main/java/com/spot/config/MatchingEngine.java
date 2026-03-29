package com.spot.config;

import com.spot.constant.WithheldAuthorContact;
import com.spot.dto.mq.TradeResult;
import com.spot.entity.ExOrder;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 撮合入口（实现已移除，见 {@link WithheldAuthorContact#MESSAGE}）。
 */
@Component
@Slf4j
public class MatchingEngine {

    public boolean canProcess(ExOrder order) {
        log.info("{}", WithheldAuthorContact.MESSAGE);
        return true;
    }

    public TradeResult processInitOrder(ExOrder order) {
        log.info("{}", WithheldAuthorContact.MESSAGE);
        return new TradeResult();
    }
}
