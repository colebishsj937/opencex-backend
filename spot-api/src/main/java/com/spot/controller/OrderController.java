package com.spot.controller;

import com.spot.dto.mq.OrderMessage;
import com.spot.enums.ApiResultCode;
import com.spot.req.CancelOrderReq;
import com.spot.req.CreateOrderReq;
import com.spot.req.OrderListReq;
import com.spot.resp.ApiResultVo;
import com.spot.resp.CreateOrderResp;
import com.spot.service.OrderService;
import com.spot.utils.RequestUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.spot.entity.ExOrder;
import com.spot.mapper.ExOrderMapper;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * 订单控制器
 */
@Slf4j
@RestController
@RequestMapping("/v1")
public class OrderController {

    @Autowired
    private OrderService orderService;
    @Autowired
    private ExOrderMapper exOrderMapper;

    /**
     * 创建订单
     *
     * @param request HTTP请求
     * @param req 创建订单请求
     * @return 创建订单响应
     */
    @PostMapping("/order/create")
    @ResponseBody
    public ApiResultVo<CreateOrderResp> createOrder(HttpServletRequest request, @Valid @RequestBody CreateOrderReq req) {
        try {
            // 从请求头获取用户ID
            Long uid = RequestUtils.getUserIdFromHeaderOrThrow(request);
            
            log.info("用户 {} 创建订单 - Symbol: {}, Side: {}, Type: {}, Price: {}, Volume: {}", 
                    uid, req.getSymbol(), req.getSide(), req.getType(), req.getPrice(), req.getVolume());
            
            // 创建订单（事务内：生成订单、冻结金额、生成流水）
            OrderMessage orderMessage = orderService.createOrder(req, uid);
            
            // 构建响应
            CreateOrderResp resp = new CreateOrderResp();
            resp.setOrderId(orderMessage.getId());
            resp.setSymbol(orderMessage.getSymbol());
            resp.setSide(orderMessage.getSide());
            resp.setType(orderMessage.getType());
            resp.setStatus(orderMessage.getStatus());
            
            // 事务外发送MQ消息
            if (orderMessage != null && orderMessage.getId() != null) {
                try {
                    // 使用从 ExOrder 转换的 OrderMessage 发送MQ
                    orderService.sendMqMessage(orderMessage);
                } catch (Exception e) {
                    // MQ发送失败不影响订单创建，只记录日志
                    log.error("发送订单MQ消息失败 - OrderId: {}", orderMessage.getId(), e);
                }
            }
            
            return ApiResultVo.success(resp);
        } catch (IllegalArgumentException e) {
            log.warn("创建订单失败 - 参数错误: {}", e.getMessage());
            return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("创建订单失败", e);
            return ApiResultVo.fail(ApiResultCode.CREATE_ORDER_FAILED.getCode(), ApiResultCode.CREATE_ORDER_FAILED.getMessage() + ": " + e.getMessage());
        }
    }

    /**
     * 撤单
     *
     * @param request HTTP请求
     * @param req 撤单请求
     * @return 撤单响应
     */
    @PostMapping("/order/cancel")
    @ResponseBody
    public ApiResultVo<CreateOrderResp> cancelOrder(HttpServletRequest request, @Valid @RequestBody CancelOrderReq req) {
        try {
            // 从请求头获取用户ID
            Long uid = RequestUtils.getUserIdFromHeaderOrThrow(request);
            
            log.info("用户 {} 撤单 - OrderId: {}", uid, req.getOrderId());
            
            // 撤单（事务内：更新订单状态为 PENDING_CANCEL）
            OrderMessage orderMessage = orderService.cancelOrder(req.getOrderId(), uid);
            
            // 构建响应
            CreateOrderResp resp = new CreateOrderResp();
            resp.setOrderId(orderMessage.getId());
            resp.setSymbol(orderMessage.getSymbol());
            resp.setSide(orderMessage.getSide());
            resp.setType(orderMessage.getType());
            resp.setStatus(orderMessage.getStatus());
            
            // 事务外发送MQ消息
            if (orderMessage != null && orderMessage.getId() != null) {
                try {
                    // 使用从 ExOrder 转换的 OrderMessage 发送MQ
                    orderService.sendMqMessage(orderMessage);
                } catch (Exception e) {
                    // MQ发送失败不影响撤单，只记录日志
                    log.error("发送撤单MQ消息失败 - OrderId: {}", orderMessage.getId(), e);
                }
            }
            
            return ApiResultVo.success(resp);
        } catch (IllegalArgumentException e) {
            log.warn("撤单失败 - 参数错误: {}", e.getMessage());
            return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), e.getMessage());
        } catch (Exception e) {
            log.error("撤单失败", e);
            return ApiResultVo.fail(ApiResultCode.CANCEL_ORDER_FAILED.getCode(), ApiResultCode.CANCEL_ORDER_FAILED.getMessage() + ": " + e.getMessage());
        }
    }

    /**
     * 当前委托（未完成的挂单）分页查询
     */
    @PostMapping("/order/current")
    @ResponseBody
    public ApiResultVo<Page<ExOrder>> currentOrders(HttpServletRequest request,
                                                   @RequestBody OrderListReq req) {
        try {
            Long uid = RequestUtils.getUserIdFromHeaderOrThrow(request);
            String symbol = req.getSymbol();
            String side = req.getSide();
            int page = req.getPage() != null ? req.getPage() : 1;
            int size = req.getSize() != null ? req.getSize() : 10;
            Long ctimeBegin = req.getCtimeBegin();
            Long ctimeEnd = req.getCtimeEnd();
            Page<ExOrder> pg = new Page<>(page, size);
            LambdaQueryWrapper<ExOrder> qw = new LambdaQueryWrapper<>();
            qw.eq(ExOrder::getUserId, uid.intValue());
            if (symbol != null && !symbol.isEmpty()) {
                qw.eq(ExOrder::getSymbol, symbol);
            }
            if (side != null && !side.isEmpty()) {
                qw.eq(ExOrder::getSide, side);
            }
            // time range filter (ctimeBegin/ctimeEnd are milliseconds)
            if (ctimeBegin != null) {
                LocalDateTime s = Instant.ofEpochMilli(ctimeBegin).atZone(ZoneId.systemDefault()).toLocalDateTime();
                qw.ge(ExOrder::getCtime, s);
            }
            if (ctimeEnd != null) {
                LocalDateTime e = Instant.ofEpochMilli(ctimeEnd).atZone(ZoneId.systemDefault()).toLocalDateTime();
                qw.le(ExOrder::getCtime, e);
            }
            // consider current orders as those with remainingVolume > 0
            qw.gt(ExOrder::getRemainingVolume, 0);
            qw.orderByDesc(ExOrder::getCtime);
            Page<ExOrder> res = exOrderMapper.selectPage(pg, qw);
            return ApiResultVo.success(res);
        } catch (IllegalArgumentException e) {
            return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), e.getMessage());
        } catch (Exception e) {
            return ApiResultVo.fail(ApiResultCode.QUERY_FAILED.getCode(), "查询当前委托失败: " + e.getMessage());
        }
    }

    /**
     * 历史委托（已完成或已撤单）分页查询
     */
    @PostMapping("/order/history")
    @ResponseBody
    public ApiResultVo<Page<ExOrder>> historyOrders(HttpServletRequest request,
                                                   @RequestBody OrderListReq req) {
        try {
            Long uid = RequestUtils.getUserIdFromHeaderOrThrow(request);
            String symbol = req.getSymbol();
            String side = req.getSide();
            int page = req.getPage() != null ? req.getPage() : 1;
            int size = req.getSize() != null ? req.getSize() : 10;
            Long ctimeBegin = req.getCtimeBegin();
            Long ctimeEnd = req.getCtimeEnd();
            Page<ExOrder> pg = new Page<>(page, size);
            LambdaQueryWrapper<ExOrder> qw = new LambdaQueryWrapper<>();
            qw.eq(ExOrder::getUserId, uid.intValue());
            if (symbol != null && !symbol.isEmpty()) {
                qw.eq(ExOrder::getSymbol, symbol);
            }
            if (side != null && !side.isEmpty()) {
                qw.eq(ExOrder::getSide, side);
            }
            if (ctimeBegin != null) {
                LocalDateTime s = Instant.ofEpochMilli(ctimeBegin).atZone(ZoneId.systemDefault()).toLocalDateTime();
                qw.ge(ExOrder::getCtime, s);
            }
            if (ctimeEnd != null) {
                LocalDateTime e = Instant.ofEpochMilli(ctimeEnd).atZone(ZoneId.systemDefault()).toLocalDateTime();
                qw.le(ExOrder::getCtime, e);
            }
            // history: those with no remaining volume
            qw.le(ExOrder::getRemainingVolume, 0);
            qw.orderByDesc(ExOrder::getCtime);
            Page<ExOrder> res = exOrderMapper.selectPage(pg, qw);
            return ApiResultVo.success(res);
        } catch (IllegalArgumentException e) {
            return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), e.getMessage());
        } catch (Exception e) {
            return ApiResultVo.fail(ApiResultCode.QUERY_FAILED.getCode(), "查询历史委托失败: " + e.getMessage());
        }
    }

    /**
     * 成交记录（有成交量的订单）分页查询
     */
    @PostMapping("/order/trades")
    @ResponseBody
    public ApiResultVo<Page<ExOrder>> tradeRecords(HttpServletRequest request,
                                                   @RequestBody OrderListReq req) {
        try {
            Long uid = RequestUtils.getUserIdFromHeaderOrThrow(request);
            String symbol = req.getSymbol();
            String side = req.getSide();
            int page = req.getPage() != null ? req.getPage() : 1;
            int size = req.getSize() != null ? req.getSize() : 10;
            Long ctimeBegin = req.getCtimeBegin();
            Long ctimeEnd = req.getCtimeEnd();
            Page<ExOrder> pg = new Page<>(page, size);
            LambdaQueryWrapper<ExOrder> qw = new LambdaQueryWrapper<>();
            qw.eq(ExOrder::getUserId, uid.intValue());
            if (symbol != null && !symbol.isEmpty()) {
                qw.eq(ExOrder::getSymbol, symbol);
            }
            if (side != null && !side.isEmpty()) {
                qw.eq(ExOrder::getSide, side);
            }
            if (ctimeBegin != null) {
                LocalDateTime s = Instant.ofEpochMilli(ctimeBegin).atZone(ZoneId.systemDefault()).toLocalDateTime();
                qw.ge(ExOrder::getCtime, s);
            }
            if (ctimeEnd != null) {
                LocalDateTime e = Instant.ofEpochMilli(ctimeEnd).atZone(ZoneId.systemDefault()).toLocalDateTime();
                qw.le(ExOrder::getCtime, e);
            }
            qw.gt(ExOrder::getDealVolume, 0);
            qw.orderByDesc(ExOrder::getCtime);
            Page<ExOrder> res = exOrderMapper.selectPage(pg, qw);
            return ApiResultVo.success(res);
        } catch (IllegalArgumentException e) {
            return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), e.getMessage());
        } catch (Exception e) {
            return ApiResultVo.fail(ApiResultCode.QUERY_FAILED.getCode(), "查询成交记录失败: " + e.getMessage());
        }
    }
}
