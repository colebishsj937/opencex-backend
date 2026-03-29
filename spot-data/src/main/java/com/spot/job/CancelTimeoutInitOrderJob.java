package com.spot.job;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.spot.entity.ExOrder;
import com.spot.enums.OrderStatus;
import com.spot.mapper.ExOrderMapper;
import com.spot.service.ExOrderService;
import com.xxl.job.core.context.XxlJobHelper;
import com.xxl.job.core.handler.annotation.XxlJob;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * <p>
 * 超时初始化订单撤单定时任务
 * 将超过3分钟且状态为0（INIT）或5（PENDING_CANCEL）的订单进行撤单
 * </p>
 *
 * @author system
 * @since 2025-01-27
 */
@Slf4j
@Component
public class CancelTimeoutInitOrderJob {

    @Autowired
    private ExOrderMapper exOrderMapper;

    @Autowired
    private ExOrderService exOrderService;

    /**
     * 执行超时订单撤单任务
     */
    @XxlJob("cancelTimeoutInitOrder")
    public void execute() {
        log.info("========== 开始执行超时初始化订单撤单定时任务 ==========");

        try {
            // 计算3分钟前的时间
            LocalDateTime threeMinutesAgo = LocalDateTime.now(ZoneOffset.UTC).minusMinutes(3);

            // 查询状态为0（INIT）或5（PENDING_CANCEL）且修改时间超过3分钟的订单
            LambdaQueryWrapper<ExOrder> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.in(ExOrder::getStatus, OrderStatus.INIT.getCode(), OrderStatus.PENDING_CANCEL.getCode())
                    .lt(ExOrder::getMtime, threeMinutesAgo)
                    .orderByAsc(ExOrder::getMtime);

            List<ExOrder> timeoutOrders = exOrderMapper.selectList(queryWrapper);

            if (timeoutOrders == null || timeoutOrders.isEmpty()) {
                log.info("未找到需要撤单的超时订单");
                XxlJobHelper.handleSuccess("未找到需要撤单的超时订单");
                return;
            }

            log.info("找到 {} 个超时初始化订单，开始撤单处理", timeoutOrders.size());

            int successCount = 0;
            int failureCount = 0;

            for (ExOrder order : timeoutOrders) {
                try {
                    boolean result = exOrderService.cancelTimeoutInitOrder(order);
                    if (result) {
                        successCount++;
                    } else {
                        failureCount++;
                    }
                } catch (Exception e) {
                    failureCount++;
                    log.error("❌ 处理超时订单撤单失败 - OrderId: {}, Error: {}",
                            order.getId(), e.getMessage(), e);
                }
            }

            String result = String.format("任务执行完成 - 总数: %d, 成功: %d, 失败: %d",
                    timeoutOrders.size(), successCount, failureCount);
            log.info("========== {} ==========", result);

            if (failureCount > 0) {
                XxlJobHelper.handleSuccess(result + "，部分订单处理失败，请查看日志");
            } else {
                XxlJobHelper.handleSuccess(result);
            }

        } catch (Exception e) {
            log.error("❌ 执行超时订单撤单任务异常", e);
            XxlJobHelper.handleFail("任务执行异常: " + e.getMessage());
            throw e;
        }
    }
}
