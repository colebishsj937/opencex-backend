package com.spot.service.impl;

import com.alibaba.fastjson.JSON;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.dto.mq.OrderMessage;
import com.spot.entity.Account;
import com.spot.entity.AccountRecord;
import com.spot.entity.ConfigSymbol;
import com.spot.entity.ExOrder;
import com.spot.enums.*;
import com.spot.mapper.ExOrderMapper;
import com.spot.req.CreateOrderReq;
import com.spot.service.AccountRecordService;
import com.spot.service.AccountService;
import com.spot.service.ConfigSymbolService;
import com.spot.service.OrderService;
import com.spot.utils.Constant;
import com.spot.utils.TimeUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/**
 * 订单服务实现类
 */
@Slf4j
@Service
public class OrderServiceImpl extends ServiceImpl<ExOrderMapper, ExOrder> implements OrderService {

    @Autowired
    private ConfigSymbolService configSymbolService;

    @Autowired
    private DefaultMQProducer mqProducer;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRecordService accountRecordService;


    @Value("${rocketmq.topic.match:SPOT_MATCH_}")
    private String matchTopic;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderMessage createOrder(CreateOrderReq req, Long userId) {
        // 数据校验
        if (!dataCheck(req)) {
            throw new IllegalArgumentException("订单数据校验失败");
        }

        // 获取交易对配置
        String symbol = req.getSymbol().toUpperCase();
        ConfigSymbol configSymbol = configSymbolService.getConfigSymbol(symbol);
        if (configSymbol == null) {
            throw new IllegalArgumentException("交易对不存在: " + symbol);
        }

        // 检查交易对是否开放
        if (configSymbol.getIsOpen() == null || configSymbol.getIsOpen() != 1) {
            throw new IllegalArgumentException("交易对未开放: " + symbol);
        }

        // 价格和数量校验
        BigDecimal price = req.getPrice() != null ? req.getPrice() : BigDecimal.ZERO;
        BigDecimal volume = req.getVolume() != null ? req.getVolume() : BigDecimal.ZERO;
        BigDecimal limitPriceMin = configSymbol.getLimitPriceMin();
        BigDecimal limitVolumeMin = configSymbol.getLimitVolumeMin();

        if (OrderType.LIMIT.getCode().equals(req.getType())) {
            // 限价单校验
            if (price.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("限价单价格必须大于0");
            }
            if (limitPriceMin != null && price.compareTo(limitPriceMin) < 0) {
                throw new IllegalArgumentException("限价单价格低于最小价格限制: " + limitPriceMin);
            }
            if (limitVolumeMin != null && volume.compareTo(limitVolumeMin) < 0) {
                throw new IllegalArgumentException("限价单数量低于最小数量限制: " + limitVolumeMin);
            }
        }

        if (OrderType.MARKET.getCode().equals(req.getType())) {
            // 市价单校验
            if (limitVolumeMin != null && volume.compareTo(limitVolumeMin) < 0) {
                throw new IllegalArgumentException("市价单数量低于最小数量限制: " + limitVolumeMin);
            }
        }

        // 确定需要冻结的币种（买入时冻结计价币种，卖出时冻结基础币种）
        String coinSymbol;
        if (OrderSide.BUY.getCode().equals(req.getSide())) {
            coinSymbol = configSymbol.getQuote(); // 买入时冻结计价币种
        } else {
            coinSymbol = configSymbol.getBase(); // 卖出时冻结基础币种
        }

        // 处理订单消息（生成订单、冻结金额、生成流水）
        // 1. 计算需要冻结的金额
        BigDecimal orderBalance = calculateOrderBalance(req, configSymbol);

        // 2. 冻结金额（从可用余额扣除，增加到冻结余额）
        Account account = freezeBalance(userId, coinSymbol, orderBalance);

        // 3. 构建 ExOrder 实体
        ExOrder exOrder = buildExOrder(req, userId, configSymbol);

        // 4. 保存订单记录
        saveOrder(exOrder);

        // 5. 生成交易流水（非机器人订单才生成流水）
        if (exOrder.getUserId() != null && exOrder.getUserId() != 1) {
            createAccountRecords(userId, account, coinSymbol, orderBalance, exOrder.getId());
        }

        // 6. 从 ExOrder 转换为 OrderMessage（用于MQ发送）
        OrderMessage orderMessage = convertToOrderMessage(exOrder);

        // 注意：MQ发送要在事务外执行，在Controller层调用
        return orderMessage;
    }

    /**
     * 数据校验
     */
    private boolean dataCheck(CreateOrderReq req) {
        if (StringUtils.isBlank(req.getSymbol())) {
            log.warn("订单请求缺少必要字段：交易对");
            return false;
        }

        if (StringUtils.isBlank(req.getSide())) {
            log.warn("订单请求缺少必要字段：买卖方向");
            return false;
        }

        // 校验买卖方向
        OrderSide orderSide = OrderSide.fromCode(req.getSide());
        if (orderSide == null) {
            log.warn("未知的买卖方向: {}", req.getSide());
            return false;
        }

        if (req.getType() == null) {
            log.warn("订单请求缺少必要字段：订单类型");
            return false;
        }

        // 校验订单类型
        OrderType orderType = OrderType.fromCode(req.getType());
        if (orderType == null) {
            log.warn("未知的订单类型: {}", req.getType());
            return false;
        }

        if (req.getVolume() == null || req.getVolume().compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("订单数量必须大于0");
            return false;
        }

        // 限价单必须要有价格
        if (OrderType.LIMIT.getCode().equals(req.getType())) {
            if (req.getPrice() == null || req.getPrice().compareTo(BigDecimal.ZERO) <= 0) {
                log.warn("限价单价格必须大于0");
                return false;
            }
        }

        return true;
    }

    /**
     * 构建 ExOrder 实体
     */
    private ExOrder buildExOrder(CreateOrderReq req, Long userId, ConfigSymbol configSymbol) {
        ExOrder exOrder = new ExOrder();

        // 设置用户ID
        exOrder.setUserId(userId != null ? userId.intValue() : null);
        
        // 设置交易对
        exOrder.setSymbol(req.getSymbol().toUpperCase());
        
        // 设置买卖方向
        exOrder.setSide(req.getSide());
        
        // 设置订单类型
        exOrder.setType(req.getType());
        
        // 设置订单状态（初始状态）
        exOrder.setStatus(OrderStatus.INIT.getCode());
        
        // 设置价格和数量
        exOrder.setPrice(req.getPrice());
        exOrder.setVolume(req.getVolume());
        
        // 设置剩余数量（初始时等于总数量）
        exOrder.setRemainingVolume(req.getVolume());

        // 设置手续费率
        if (configSymbol.getTakerFee() != null) {
            exOrder.setFeeRateTaker(configSymbol.getTakerFee().doubleValue());
        }
        if (configSymbol.getMakerFee() != null) {
            exOrder.setFeeRateMaker(configSymbol.getMakerFee().doubleValue());
        }

        // 设置手续费币种（根据买卖方向确定）
        if (OrderSide.BUY.getCode().equals(req.getSide())) {
            // 买单：手续费币种为基础币
            exOrder.setFeeCoin(configSymbol.getBase() != null ? configSymbol.getBase() : "");
        } else {
            // 卖单：手续费币种为计价币
            exOrder.setFeeCoin(configSymbol.getQuote() != null ? configSymbol.getQuote() : "");
        }

        // 设置订单来源（默认web）
        exOrder.setSource(req.getSource() != null ? req.getSource() : 1);

        // 初始化其他字段
        exOrder.setDealVolume(BigDecimal.ZERO);
        exOrder.setDealMoney(BigDecimal.ZERO);
        exOrder.setAvgPrice(BigDecimal.ZERO);
        exOrder.setFee(BigDecimal.ZERO);
        exOrder.setRefundVolume(BigDecimal.ZERO);
        exOrder.setCtime(LocalDateTime.now(ZoneOffset.UTC));
        exOrder.setMtime(LocalDateTime.now(ZoneOffset.UTC));

        return exOrder;
    }

    /**
     * 从 ExOrder 转换为 OrderMessage
     */
    private OrderMessage convertToOrderMessage(ExOrder exOrder) {
        OrderMessage orderMessage = new OrderMessage();

        // 复制基本字段
        orderMessage.setId(exOrder.getId());
        orderMessage.setUserId(exOrder.getUserId());
        orderMessage.setSymbol(exOrder.getSymbol());
        orderMessage.setSide(exOrder.getSide());
        orderMessage.setType(exOrder.getType());
        orderMessage.setStatus(exOrder.getStatus());
        orderMessage.setPrice(exOrder.getPrice());
        orderMessage.setVolume(exOrder.getVolume());
        orderMessage.setFeeRateMaker(exOrder.getFeeRateMaker());
        orderMessage.setFeeRateTaker(exOrder.getFeeRateTaker());
        orderMessage.setFee(exOrder.getFee());
        orderMessage.setDealVolume(exOrder.getDealVolume());
        orderMessage.setDealMoney(exOrder.getDealMoney());
        orderMessage.setAvgPrice(exOrder.getAvgPrice());
        orderMessage.setSource(exOrder.getSource());
        orderMessage.setRefundVolume(exOrder.getRefundVolume() != null ? exOrder.getRefundVolume() : BigDecimal.ZERO);
        orderMessage.setCtime(exOrder.getCtime());
        orderMessage.setMtime(exOrder.getMtime());

        // OrderMessage 特有的字段
        orderMessage.setTimestamp(System.currentTimeMillis());
        orderMessage.setMessageId(UUID.randomUUID().toString());
        
        // feeCoinRate 字段（如果 ExOrder 没有，可以设置为 null 或默认值）
        orderMessage.setFeeCoinRate(null);

        return orderMessage;
    }


    /**
     * 计算需要冻结的金额
     */
    private BigDecimal calculateOrderBalance(CreateOrderReq req, ConfigSymbol configSymbol) {
        BigDecimal orderBalance = BigDecimal.ZERO;
        if (OrderSide.BUY.getCode().equals(req.getSide())) {
            if (OrderType.LIMIT.getCode().equals(req.getType())) {
                // 限价买单：价格 * 数量
                orderBalance = req.getPrice().multiply(req.getVolume());
                orderBalance = orderBalance.setScale(configSymbol.getPricePre(), RoundingMode.UP);
            } else if (OrderType.MARKET.getCode().equals(req.getType())) {
                // 市价买单：数量（计价币种）
                orderBalance = req.getVolume();
            }
        } else if (OrderSide.SELL.getCode().equals(req.getSide())) {
            // 卖单：数量（基础币种）
            orderBalance = req.getVolume();
        }
        return orderBalance;
    }

    /**
     * 冻结金额：从可用余额扣除，增加到冻结余额（原子操作）
     *
     * @param userId       用户ID
     * @param coinSymbol   币种符号
     * @param orderBalance 冻结金额
     * @return 账户对象
     */
    private Account freezeBalance(Long userId, String coinSymbol, BigDecimal orderBalance) {
        // 获取或创建账户
        Account account = accountService.getByUidAndSymbol(userId, coinSymbol);
        if (account == null) {
            throw new IllegalArgumentException("账户不存在: " + coinSymbol);
        }

        // 使用原子操作：从可用余额扣除，同时增加到冻结余额
        int result = accountService.freezeFromAvailableToFrozen(account.getId(), orderBalance);
        if (result <= 0) {
            log.warn("账户余额不足 - UserId: {}, Symbol: {}, AccountId: {}, Required: {}",
                    userId, coinSymbol, account.getId(), orderBalance);
            throw new IllegalArgumentException("账户余额不足");
        }

        return account;
    }

    /**
     * 创建账户流水记录
     * 冻结操作：从可用余额转移到冻结余额，总金额不变
     *
     * @param userId       用户ID
     * @param account      账户对象
     * @param coinSymbol   币种符号
     * @param orderBalance 订单金额
     * @param orderId      订单ID
     */
    private void createAccountRecords(Long userId, Account account, String coinSymbol,
                                      BigDecimal orderBalance, Long orderId) {
        // 记录冻结操作的流水（冻结操作，总金额不变）
        AccountRecord record = new AccountRecord();
        record.setUid(userId);
        record.setAccountId(account.getId());
        record.setSymbol(coinSymbol);
        record.setAmount(orderBalance);
        record.setSource(Constant.ACCOUNT_RECORD_SOURCE_EX_ORDER);
        record.setLinkId(orderId);
        record.setType(AccountRecordType.ORDER.getCode());
        record.setOperateType(AccountRecordOperateType.FREEZE.getCode());
        record.setStatus(AccountRecordStatus.COMPLETED.getCode());
        record.setIsChanges(AccountRecordIsChanges.NO.getCode());
        record.setRemark("下单冻结金额");
        record.setCtime(TimeUtils.now());
        record.setMtime(TimeUtils.now());
        accountRecordService.save(record);
    }

    /**
     * 保存订单
     */
    private void saveOrder(ExOrder exOrder) {
        // 确保时间字段已设置
        if (exOrder.getCtime() == null) {
            exOrder.setCtime(LocalDateTime.now(ZoneOffset.UTC));
        }
        if (exOrder.getMtime() == null) {
            exOrder.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        }

        // 确保数值字段不为 null
        if (exOrder.getFee() == null) {
            exOrder.setFee(BigDecimal.ZERO);
        }
        if (exOrder.getDealMoney() == null) {
            exOrder.setDealMoney(BigDecimal.ZERO);
        }
        if (exOrder.getDealVolume() == null) {
            exOrder.setDealVolume(BigDecimal.ZERO);
        }
        if (exOrder.getAvgPrice() == null) {
            exOrder.setAvgPrice(BigDecimal.ZERO);
        }
        if (exOrder.getRefundVolume() == null) {
            exOrder.setRefundVolume(BigDecimal.ZERO);
        }

        // 保存订单
        this.save(exOrder);
    }


    /**
     * 撤单
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public OrderMessage cancelOrder(Long orderId, Long userId) {
        if (orderId == null) {
            throw new IllegalArgumentException("订单ID不能为空");
        }
        if (userId == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        // 1. 查询订单
        ExOrder exOrder = this.getById(orderId);
        if (exOrder == null) {
            throw new IllegalArgumentException("订单不存在: " + orderId);
        }

        // 2. 验证订单所有者
        if (exOrder.getUserId() == null || !exOrder.getUserId().equals(userId.intValue())) {
            throw new IllegalArgumentException("无权操作该订单: " + orderId);
        }

        // 3. 验证订单状态（只有 NEW 或 PART_FILLED 状态的订单可以撤单）
        OrderStatus currentStatus = OrderStatus.fromCode(exOrder.getStatus());
        if (currentStatus == null || !currentStatus.isCancelable()) {
            throw new IllegalArgumentException("订单状态不允许撤单: " + orderId + ", 当前状态: " + 
                    (currentStatus != null ? currentStatus.getDescription() : exOrder.getStatus()));
        }

        // 4. 更新订单状态为 PENDING_CANCEL
        exOrder.setStatus(OrderStatus.PENDING_CANCEL.getCode());
        exOrder.setMtime(LocalDateTime.now(ZoneOffset.UTC));
        this.updateById(exOrder);

        // 5. 从 ExOrder 转换为 OrderMessage（状态为 PENDING_CANCEL）
        OrderMessage orderMessage = convertToOrderMessage(exOrder);

        log.info("撤单成功 - OrderId: {}, UserId: {}, Symbol: {}, Status: {}", 
                orderId, userId, exOrder.getSymbol(), OrderStatus.PENDING_CANCEL.getDescription());

        // 注意：MQ发送要在事务外执行，在Controller层调用
        return orderMessage;
    }

    /**
     * 发送MQ消息（事务外调用）
     */
    @Override
    public void sendMqMessage(OrderMessage orderMessage) {
        try {
            // 转换为JSON字符串
            String messageBody = JSON.toJSONString(orderMessage);

            // 构建Topic名称
            String topic = matchTopic + orderMessage.getSymbol();

            // 创建MQ消息
            Message message = new Message(topic, messageBody.getBytes(StandardCharsets.UTF_8));

            // 发送MQ消息
            SendResult sendResult = mqProducer.send(message);

            log.info("订单消息发送成功 - OrderId: {}, Symbol: {}, Topic: {}, MsgId: {}",
                    orderMessage.getId(), orderMessage.getSymbol(), topic, sendResult.getMsgId());
        } catch (Exception e) {
            log.error("发送订单消息失败 - OrderId: {}, Symbol: {}, Error: {}",
                    orderMessage.getId(), orderMessage.getSymbol(), e.getMessage(), e);
            throw new RuntimeException("发送订单消息失败: " + e.getMessage(), e);
        }
    }
}
