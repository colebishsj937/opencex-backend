package com.spot.service.impl;

import com.spot.dto.mq.TradeRecord;
import com.spot.dto.mq.TradeResult;
import com.spot.entity.Account;
import com.spot.entity.AccountRecord;
import com.spot.entity.ConfigSymbol;
import com.spot.entity.ExOrder;
import com.spot.entity.ExTrade;
import com.spot.enums.AccountRecordIsChanges;
import com.spot.enums.AccountRecordOperateType;
import com.spot.enums.AccountRecordStatus;
import com.spot.enums.AccountRecordType;
import com.spot.enums.OrderSide;
import com.spot.enums.OrderStatus;
import com.spot.enums.OrderType;
import com.spot.service.AccountRecordService;
import com.spot.service.AccountService;
import com.spot.service.ConfigSymbolService;
import com.spot.service.ExOrderService;
import com.spot.service.ExTradeService;
import com.spot.service.TradeResultService;
import com.spot.utils.Constant;
import com.spot.utils.TimeUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 交易结果处理服务实现类
 */
@Slf4j
@Service
public class TradeResultServiceImpl implements TradeResultService {

    @Autowired
    private ExOrderService exOrderService;

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRecordService accountRecordService;

    @Autowired
    private ConfigSymbolService configSymbolService;

    @Autowired
    private ExTradeService exTradeService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processTradeResult(TradeResult tradeResult) {
        if (tradeResult == null) {
            log.warn("交易结果为空，跳过处理");
            return;
        }

        // TODO: 实现处理交易结果
        // 联系作者tg: @maotouying_cc
    }

    /**
     * 根据成交记录更新订单信息
     * 
     * @param order 订单对象（从TradeResult中获取，需要查询数据库获取最新状态）
     * @param tradeRecord 成交记录
     * @param isTaker true-吃单订单，false-挂单订单
     */
    private void updateOrderFromTradeRecord(ExOrder order, TradeRecord tradeRecord, boolean isTaker) {
        if (order == null || order.getId() == null || order.getId() <= 0) {
            log.warn("订单ID无效，跳过更新 - OrderId: {}", order != null ? order.getId() : "null");
            return;
        }

        try {
            // 先查询数据库获取最新订单状态
            ExOrder dbOrder = exOrderService.getById(order.getId());
            if (dbOrder == null) {
                log.warn("数据库中未找到订单，跳过更新 - OrderId: {}", order.getId());
                return;
            }

            // 检查订单状态，状态为FILLED或CANCELED的数据代表已经消费过了，不需要再处理
            if (OrderStatus.FILLED.getCode().equals(dbOrder.getStatus()) || 
                OrderStatus.CANCELED.getCode().equals(dbOrder.getStatus())) {
                return;
            }

            // 获取交易对配置（用于精度计算）
            ConfigSymbol configSymbol = configSymbolService.getConfigSymbol(dbOrder.getSymbol());
            if (configSymbol == null) {
                log.error("未找到交易对配置，无法更新订单 - Symbol: {}, OrderId: {}", 
                        dbOrder.getSymbol(), order.getId());
                throw new RuntimeException("未找到交易对配置");
            }

            // 获取成交数量和金额
            BigDecimal tradeVolume = tradeRecord.getTradeVolume();
            BigDecimal tradeAmount = tradeRecord.getTradeAmount();
            BigDecimal tradePrice = tradeRecord.getTradePrice();

            if (tradeVolume == null || tradeAmount == null || tradePrice == null) {
                log.error("成交记录数据不完整，无法更新订单 - OrderId: {}, TradeVolume: {}, TradeAmount: {}, TradePrice: {}", 
                        order.getId(), tradeVolume, tradeAmount, tradePrice);
                throw new RuntimeException("成交记录数据不完整");
            }

            dbOrder.setDealMoney(tradeAmount);
            dbOrder.setDealVolume(tradeVolume);
            dbOrder.setAvgPrice(tradePrice);

            // 获取手续费（从成交记录中获取）
            BigDecimal tradeFee = isTaker ? tradeRecord.getTakerFee() : tradeRecord.getMakerFee();
            if (tradeFee == null) {
                tradeFee = BigDecimal.ZERO;
            }

            // 确定手续费币种（从订单中获取，如果没有则根据买卖方向确定）
            String feeCoin = dbOrder.getFeeCoin();
            if (feeCoin == null || feeCoin.trim().isEmpty()) {
                // 根据买卖方向确定手续费币种
                if (OrderSide.BUY.getCode().equals(dbOrder.getSide())) {
                    // 买单：手续费币种为基础币
                    feeCoin = configSymbol.getBase();
                } else {
                    // 卖单：手续费币种为计价币
                    feeCoin = configSymbol.getQuote();
                }
            }
            // 回退金额（如果有小额剩余，需要设置，这里暂时设为0，后续根据业务逻辑调整）
            BigDecimal refundVolume = BigDecimal.ZERO;

            // 更新订单信息
            dbOrder.setRemainingVolume(BigDecimal.ZERO);
            dbOrder.setFee(tradeFee);
            dbOrder.setFeeCoin(feeCoin);
            dbOrder.setStatus(order.getStatus());
            dbOrder.setRefundVolume(refundVolume);
            dbOrder.setMtime(TimeUtils.now());

            // 更新到数据库
           exOrderService.updateById(dbOrder);
        } catch (Exception e) {
            log.error("根据成交记录更新订单失败 - OrderId: {}, IsTaker: {}", order.getId(), isTaker, e);
            throw e;
        }
    }

    /**
     * 根据成交结果更新账户余额
     * 扣除用户币种的不可用（冻结余额），增加用户获取币种的可用（可用余额）
     * 
     * @param tradeResult 交易结果
     * @param tradeRecord 成交记录
     */
    private void updateAccountBalanceFromTrade(TradeResult tradeResult, TradeRecord tradeRecord) {
        if (tradeRecord == null) {
            log.warn("成交记录为空，无法更新账户余额");
            return;
        }

        // 获取交易对配置
        String symbol = tradeRecord.getSymbol();
        ConfigSymbol configSymbol = configSymbolService.getConfigSymbol(symbol);
        if (configSymbol == null) {
            log.error("未找到交易对配置，无法更新账户余额 - Symbol: {}", symbol);
            throw new RuntimeException("未找到交易对配置");
        }

        String baseCurrency = configSymbol.getBase();   // 基础币种
        String quoteCurrency = configSymbol.getQuote();  // 计价币种

        BigDecimal tradeVolume = tradeRecord.getTradeVolume();  // 成交数量（基础币）
        BigDecimal tradeAmount = tradeRecord.getTradeAmount();   // 成交金额（计价币）

        if (tradeVolume == null || tradeAmount == null) {
            log.error("成交记录数据不完整，无法更新账户余额 - TradeVolume: {}, TradeAmount: {}", 
                    tradeVolume, tradeAmount);
            throw new RuntimeException("成交记录数据不完整");
        }

        // 处理Taker订单的账户余额更新
        ExOrder takerOrder = tradeResult.getTakerOrder();
        if (takerOrder != null && takerOrder.getId() != null && takerOrder.getId() > 0 
                && takerOrder.getUserId() != null) {
            updateOrderAccountBalance(takerOrder, tradeRecord, baseCurrency, quoteCurrency, true);
        }

        // 处理Maker订单的账户余额更新
        ExOrder makerOrder = tradeResult.getMakerOrder();
        if (makerOrder != null && makerOrder.getId() != null && makerOrder.getId() > 0 
                && makerOrder.getUserId() != null) {
            updateOrderAccountBalance(makerOrder, tradeRecord, baseCurrency, quoteCurrency, false);
        }
    }

    /**
     * 更新单个订单的账户余额
     * 
     * @param order 订单
     * @param tradeRecord 成交记录
     * @param baseCurrency 基础币种
     * @param quoteCurrency 计价币种
     * @param isTaker true-吃单订单，false-挂单订单
     */
    private void updateOrderAccountBalance(ExOrder order, TradeRecord tradeRecord, 
                                          String baseCurrency, String quoteCurrency, boolean isTaker) {
        if (order == null || order.getUserId() == null) {
            log.warn("订单信息不完整，无法更新账户余额 - OrderId: {}", order != null ? order.getId() : "null");
            return;
        }

        BigDecimal tradeVolume = tradeRecord.getTradeVolume();
        BigDecimal tradeAmount = tradeRecord.getTradeAmount();
        BigDecimal fee = isTaker ? tradeRecord.getTakerFee() : tradeRecord.getMakerFee();
        if (fee == null) {
            fee = BigDecimal.ZERO;
        }

        // 确定手续费币种
        String feeCoin = order.getFeeCoin();
        if (feeCoin == null || feeCoin.trim().isEmpty()) {
            if (OrderSide.BUY.getCode().equals(order.getSide())) {
                feeCoin = baseCurrency;  // 买单手续费为基础币
            } else {
                feeCoin = quoteCurrency; // 卖单手续费为计价币
            }
        }
        BigDecimal refundVolume = order.getRefundVolume();
        try {
            // 先查询该用户交易对的 base 和 quote 两个账户
            Account baseAccount = accountService.getByUidAndSymbol(
                    Long.valueOf(order.getUserId()), baseCurrency);
            if (baseAccount == null) {
                log.error("未找到基础币账户 - Uid: {}, Symbol: {}, Currency: {}", 
                        order.getUserId(), order.getSymbol(), baseCurrency);
                throw new RuntimeException("未找到基础币账户");
            }

            Account quoteAccount = accountService.getByUidAndSymbol(
                    Long.valueOf(order.getUserId()), quoteCurrency);
            if (quoteAccount == null) {
                log.error("未找到计价币账户 - Uid: {}, Symbol: {}, Currency: {}", 
                        order.getUserId(), order.getSymbol(), quoteCurrency);
                throw new RuntimeException("未找到计价币账户");
            }

            if (OrderSide.BUY.getCode().equals(order.getSide())) {
                // 买单：扣除 quote 的冻结，增加 base 的可用
                updateBuyOrderAccountBalance(order, baseAccount, quoteAccount, tradeAmount, tradeVolume, fee, feeCoin, refundVolume);
            } else {
                // 卖单：扣除 base 的冻结，增加 quote 的可用
                updateSellOrderAccountBalance(order, baseAccount, quoteAccount, tradeVolume, tradeAmount, fee, feeCoin, refundVolume);
            }


        } catch (Exception e) {
            log.error("更新订单账户余额失败 - OrderId: {}, IsTaker: {}", order.getId(), isTaker, e);
            throw e;
        }
    }

    /**
     * 更新买单账户余额
     * 扣除 quote 的冻结，增加 base 的可用
     * 
     * @param order 订单
     * @param baseAccount 基础币账户
     * @param quoteAccount 计价币账户
     * @param tradeAmount 成交金额（计价币）
     * @param tradeVolume 成交数量（基础币）
     * @param fee 手续费
     * @param feeCoin 手续费币种
     * @param refundVolume 退款金额
     */
    private void updateBuyOrderAccountBalance(ExOrder order, Account baseAccount, Account quoteAccount,
                                             BigDecimal tradeAmount, BigDecimal tradeVolume,
                                             BigDecimal fee, String feeCoin, BigDecimal refundVolume) {
        // 1. 扣除计价币冻结余额
        int updateResult1 = accountService.deductFrozenBalance(
                quoteAccount.getId(), tradeAmount);
        if (updateResult1 <= 0) {
            log.error("扣除计价币冻结余额失败 - AccountId: {}, Amount: {}", 
                    quoteAccount.getId(), tradeAmount);
            throw new RuntimeException("扣除计价币冻结余额失败");
        }
        // 记录流水：扣除冻结余额（冻结操作，总金额不变）
        createAccountRecord(order.getUserId().longValue(), quoteAccount.getId(), quoteAccount.getSymbol(),
                tradeAmount, AccountRecordType.TRADE.getCode(), AccountRecordOperateType.FREEZE.getCode(),
                order.getId(), "成交扣除计价币冻结余额", AccountRecordIsChanges.NO.getCode());

        // 2. 增加基础币可用余额
        int updateResult2 = accountService.addAvailableBalance(
                baseAccount.getId(), tradeVolume);
        if (updateResult2 <= 0) {
            log.error("增加基础币可用余额失败 - AccountId: {}, Volume: {}", 
                    baseAccount.getId(), tradeVolume);
            throw new RuntimeException("增加基础币可用余额失败");
        }
        // 记录流水：增加可用余额（加操作，总金额变动）
        createAccountRecord(order.getUserId().longValue(), baseAccount.getId(), baseAccount.getSymbol(),
                tradeVolume, AccountRecordType.TRADE.getCode(), AccountRecordOperateType.ADD.getCode(),
                order.getId(), "成交增加基础币可用余额", AccountRecordIsChanges.YES.getCode());

        // 3. 扣除手续费：直接扣除获取币（base）的可用余额
        if (fee != null && fee.compareTo(BigDecimal.ZERO) > 0) {
            // 从可用余额扣除手续费（先增加再扣除，或者直接扣除）
            // 由于手续费是从获取的币种扣除，这里需要从可用余额扣除
            // 但 AccountService 没有 deductFee 方法，我们需要使用 addAvailableBalance 的负数，或者创建一个新方法
            // 暂时使用 addAvailableBalance 的负数来扣除
            int feeResult = accountService.addAvailableBalance(baseAccount.getId(), fee.negate());
            if (feeResult <= 0) {
                log.error("扣除基础币手续费失败 - AccountId: {}, Fee: {}", 
                        baseAccount.getId(), fee);
                throw new RuntimeException("扣除基础币手续费失败");
            }
            // 记录流水：扣除手续费（减操作，总金额变动）
            createAccountRecord(order.getUserId().longValue(), baseAccount.getId(), baseAccount.getSymbol(),
                    fee, AccountRecordType.FEE.getCode(), AccountRecordOperateType.SUBTRACT.getCode(),
                    order.getId(), "成交扣除手续费", AccountRecordIsChanges.YES.getCode());
        }

        // 4. 处理退款：扣除 quote 的冻结，增加 quote 的可用
        if (refundVolume != null && refundVolume.compareTo(BigDecimal.ZERO) > 0) {
            int refundResult = accountService.refundFromFrozenToAvailable(
                    quoteAccount.getId(), refundVolume);
            if (refundResult <= 0) {
                log.error("买单退款失败 - AccountId: {}, RefundVolume: {}",
                        quoteAccount.getId(), refundVolume);
                throw new RuntimeException("买单退款失败");
            }
            // 记录流水：退款（解冻，总金额不变）
            createAccountRecord(order.getUserId().longValue(), quoteAccount.getId(), quoteAccount.getSymbol(),
                    refundVolume, AccountRecordType.UNFREEZE.getCode(), AccountRecordOperateType.UNFREEZE.getCode(),
                    order.getId(), "成交退款", AccountRecordIsChanges.NO.getCode());
        }
    }

    /**
     * 更新卖单账户余额
     * 扣除 base 的冻结，增加 quote 的可用
     * 
     * @param order 订单
     * @param baseAccount 基础币账户
     * @param quoteAccount 计价币账户
     * @param tradeVolume 成交数量（基础币）
     * @param tradeAmount 成交金额（计价币）
     * @param fee 手续费
     * @param feeCoin 手续费币种
     * @param refundVolume 退款数量
     */
    private void updateSellOrderAccountBalance(ExOrder order, Account baseAccount, Account quoteAccount,
                                              BigDecimal tradeVolume, BigDecimal tradeAmount,
                                              BigDecimal fee, String feeCoin, BigDecimal refundVolume) {
        // 1. 扣除基础币冻结余额
        int updateResult1 = accountService.deductFrozenBalance(
                baseAccount.getId(), tradeVolume);
        if (updateResult1 <= 0) {
            log.error("扣除基础币冻结余额失败 - AccountId: {}, Volume: {}", 
                    baseAccount.getId(), tradeVolume);
            throw new RuntimeException("扣除基础币冻结余额失败");
        }
        // 记录流水：扣除冻结余额（冻结操作，总金额不变）
        createAccountRecord(order.getUserId().longValue(), baseAccount.getId(), baseAccount.getSymbol(),
                tradeVolume, AccountRecordType.TRADE.getCode(), AccountRecordOperateType.FREEZE.getCode(),
                order.getId(), "成交扣除基础币冻结余额", AccountRecordIsChanges.NO.getCode());

        // 2. 增加计价币可用余额
        int updateResult2 = accountService.addAvailableBalance(
                quoteAccount.getId(), tradeAmount);
        if (updateResult2 <= 0) {
            log.error("增加计价币可用余额失败 - AccountId: {}, Amount: {}", 
                    quoteAccount.getId(), tradeAmount);
            throw new RuntimeException("增加计价币可用余额失败");
        }
        // 记录流水：增加可用余额（加操作，总金额变动）
        createAccountRecord(order.getUserId().longValue(), quoteAccount.getId(), quoteAccount.getSymbol(),
                tradeAmount, AccountRecordType.TRADE.getCode(), AccountRecordOperateType.ADD.getCode(),
                order.getId(), "成交增加计价币可用余额", AccountRecordIsChanges.YES.getCode());

        // 3. 扣除手续费：直接扣除获取币（quote）的可用余额
        if (fee != null && fee.compareTo(BigDecimal.ZERO) > 0) {
            // 从可用余额扣除手续费
            int feeResult = accountService.addAvailableBalance(quoteAccount.getId(), fee.negate());
            if (feeResult <= 0) {
                log.error("扣除计价币手续费失败 - AccountId: {}, Fee: {}", 
                        quoteAccount.getId(), fee);
                throw new RuntimeException("扣除计价币手续费失败");
            }
            // 记录流水：扣除手续费（减操作，总金额变动）
            createAccountRecord(order.getUserId().longValue(), quoteAccount.getId(), quoteAccount.getSymbol(),
                    fee, AccountRecordType.FEE.getCode(), AccountRecordOperateType.SUBTRACT.getCode(),
                    order.getId(), "成交扣除手续费", AccountRecordIsChanges.YES.getCode());
        }

        // 4. 处理退款：扣除 base 的冻结，增加 base 的可用
        if (refundVolume != null && refundVolume.compareTo(BigDecimal.ZERO) > 0) {
            int refundResult = accountService.refundFromFrozenToAvailable(
                    baseAccount.getId(), refundVolume);
            if (refundResult <= 0) {
                log.error("卖单退款失败 - AccountId: {}, RefundVolume: {}",
                        baseAccount.getId(), refundVolume);
                throw new RuntimeException("卖单退款失败");
            }
            // 记录流水：退款（解冻，总金额不变）
            createAccountRecord(order.getUserId().longValue(), baseAccount.getId(), baseAccount.getSymbol(),
                    refundVolume, AccountRecordType.UNFREEZE.getCode(), AccountRecordOperateType.UNFREEZE.getCode(),
                    order.getId(), "成交退款", AccountRecordIsChanges.NO.getCode());
        }
    }

    /**
     * 插入成交记录（ExTrade）
     * 
     * @param tradeResult 交易结果
     * @param tradeRecord 成交记录
     */
    private void insertTradeRecord(TradeResult tradeResult, TradeRecord tradeRecord) {
        if (tradeRecord == null) {
            log.warn("成交记录为空，无法插入成交记录");
            return;
        }

        try {
            ExOrder takerOrder = tradeResult.getTakerOrder();
            ExOrder makerOrder = tradeResult.getMakerOrder();

            // 判断是否为系统单（订单为空或订单ID无效）
            boolean isTakerSystemOrder = (takerOrder == null || takerOrder.getId() == null || takerOrder.getId() <= 0);
            boolean isMakerSystemOrder = (makerOrder == null || makerOrder.getId() == null || makerOrder.getId() <= 0);

            // 创建成交记录
            ExTrade exTrade = new ExTrade();
            exTrade.setSymbol(tradeRecord.getSymbol());
            exTrade.setPrice(tradeRecord.getTradePrice());
            exTrade.setVolume(tradeRecord.getTradeVolume());
            exTrade.setTrendSide(tradeRecord.getTakerSide());
            exTrade.setCtime(tradeRecord.getTradeTime());
            exTrade.setMtime(tradeRecord.getTradeTime());

            // 根据吃单方向确定买卖双方
            if (OrderSide.BUY.getCode().equals(tradeRecord.getTakerSide())) {
                // 吃单是买单：taker是买方，maker是卖方
                // 处理订单ID：系统单为0，正常订单使用实际ID
                exTrade.setBidId(isTakerSystemOrder ? 0L : takerOrder.getId());
                exTrade.setAskId(isMakerSystemOrder ? 0L : makerOrder.getId());
                // 处理用户ID：系统单为1，正常订单使用实际用户ID
                exTrade.setBidUserId(isTakerSystemOrder ? 1 : 
                        (tradeRecord.getTakerUserId() != null ? tradeRecord.getTakerUserId() : 1));
                exTrade.setAskUserId(isMakerSystemOrder ? 1 : 
                        (tradeRecord.getMakerUserId() != null ? tradeRecord.getMakerUserId() : 1));
                // 处理手续费：系统单为0，正常订单使用实际手续费
                exTrade.setBuyFee(isTakerSystemOrder ? BigDecimal.ZERO : 
                        (tradeRecord.getTakerFee() != null ? tradeRecord.getTakerFee() : BigDecimal.ZERO));
                exTrade.setSellFee(isMakerSystemOrder ? BigDecimal.ZERO : 
                        (tradeRecord.getMakerFee() != null ? tradeRecord.getMakerFee() : BigDecimal.ZERO));
                // 获取手续费币种（系统单不需要设置）
                if (!isTakerSystemOrder && takerOrder.getFeeCoin() != null) {
                    exTrade.setBuyFeeCoin(takerOrder.getFeeCoin());
                }
                if (!isMakerSystemOrder && makerOrder.getFeeCoin() != null) {
                    exTrade.setSellFeeCoin(makerOrder.getFeeCoin());
                }
            } else {
                // 吃单是卖单：taker是卖方，maker是买方
                // 处理订单ID：系统单为0，正常订单使用实际ID
                exTrade.setBidId(isMakerSystemOrder ? 0L : makerOrder.getId());
                exTrade.setAskId(isTakerSystemOrder ? 0L : takerOrder.getId());
                // 处理用户ID：系统单为1，正常订单使用实际用户ID
                exTrade.setBidUserId(isMakerSystemOrder ? 1 : 
                        (tradeRecord.getMakerUserId() != null ? tradeRecord.getMakerUserId() : 1));
                exTrade.setAskUserId(isTakerSystemOrder ? 1 : 
                        (tradeRecord.getTakerUserId() != null ? tradeRecord.getTakerUserId() : 1));
                // 处理手续费：系统单为0，正常订单使用实际手续费
                exTrade.setBuyFee(isMakerSystemOrder ? BigDecimal.ZERO : 
                        (tradeRecord.getMakerFee() != null ? tradeRecord.getMakerFee() : BigDecimal.ZERO));
                exTrade.setSellFee(isTakerSystemOrder ? BigDecimal.ZERO : 
                        (tradeRecord.getTakerFee() != null ? tradeRecord.getTakerFee() : BigDecimal.ZERO));
                // 获取手续费币种（系统单不需要设置）
                if (!isMakerSystemOrder && makerOrder.getFeeCoin() != null) {
                    exTrade.setBuyFeeCoin(makerOrder.getFeeCoin());
                }
                if (!isTakerSystemOrder && takerOrder.getFeeCoin() != null) {
                    exTrade.setSellFeeCoin(takerOrder.getFeeCoin());
                }
            }

            // 保存成交记录
            boolean saved = exTradeService.save(exTrade);
            if (!saved) {
                log.error("保存成交记录失败 - TakerOrderId: {}, MakerOrderId: {}, TradePrice: {}, TradeVolume: {}",
                        isTakerSystemOrder ? 0L : (takerOrder != null ? takerOrder.getId() : null),
                        isMakerSystemOrder ? 0L : (makerOrder != null ? makerOrder.getId() : null),
                        tradeRecord.getTradePrice(), tradeRecord.getTradeVolume());
                throw new RuntimeException("保存成交记录失败");
            }

        } catch (Exception e) {
            log.error("插入成交记录失败 - TakerOrderId: {}, MakerOrderId: {}",
                    tradeResult.getTakerOrder() != null ? tradeResult.getTakerOrder().getId() : "null",
                    tradeResult.getMakerOrder() != null ? tradeResult.getMakerOrder().getId() : "null", e);
            throw new RuntimeException("插入成交记录失败", e);
        }
    }

    /**
     * 创建账户流水记录
     * 
     * @param uid 用户ID
     * @param accountId 账户ID
     * @param symbol 币种
     * @param amount 金额
     * @param type 流水类型（AccountRecordType）
     * @param operateType 操作类型（AccountRecordOperateType）
     * @param linkId 关联ID（订单ID）
     * @param remark 备注
     * @param isChanges 是否有总金额变动（AccountRecordIsChanges）
     */
    private void createAccountRecord(Long uid, Long accountId, String symbol, BigDecimal amount,
                                    Integer type, Integer operateType, Long linkId, String remark,
                                    Integer isChanges) {
        try {
            AccountRecord accountRecord = new AccountRecord();
            accountRecord.setUid(uid);
            accountRecord.setAccountId(accountId);
            accountRecord.setSymbol(symbol);
            accountRecord.setAmount(amount);
            accountRecord.setSource(Constant.ACCOUNT_RECORD_SOURCE_EX_ORDER);
            accountRecord.setLinkId(linkId);
            accountRecord.setType(type);
            accountRecord.setOperateType(operateType);
            accountRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
            accountRecord.setIsChanges(isChanges); // 根据操作类型设置：冻结/解冻=NO，加/减=YES
            accountRecord.setRemark(remark);
            accountRecord.setCtime(TimeUtils.now());
            accountRecord.setMtime(TimeUtils.now());

            boolean saved = accountRecordService.save(accountRecord);
            if (!saved) {
                log.error("保存账户流水失败 - AccountId: {}, Amount: {}, Type: {}", accountId, amount, type);
                throw new RuntimeException("保存账户流水失败");
            }
        } catch (Exception e) {
            log.error("创建账户流水失败 - AccountId: {}, Amount: {}, Type: {}", accountId, amount, type, e);
            throw new RuntimeException("创建账户流水失败", e);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processCancelResult(TradeResult tradeResult) {
        if (tradeResult == null) {
            log.warn("撤单结果为空，跳过处理");
            return;
        }

        ExOrder takerOrder = tradeResult.getTakerOrder();
        if (takerOrder == null || takerOrder.getId() == null) {
            log.warn("撤单结果中订单信息为空，跳过处理 - MessageId: {}", tradeResult.getMessageId());
            return;
        }

        try {

            // 1. 从数据库获取订单最新状态
            ExOrder dbOrder = exOrderService.getById(takerOrder.getId());
            if (dbOrder == null) {
                log.error("订单不存在 - OrderId: {}", takerOrder.getId());
                return;
            }

            // 2. 验证订单状态必须是PENDING_CANCEL才能撤单
            if (dbOrder.getStatus() == null || !dbOrder.getStatus().equals(OrderStatus.PENDING_CANCEL.getCode())) {
                log.warn("订单状态不是PENDING_CANCEL，无法撤单 - OrderId: {}, Status: {}",
                        dbOrder.getId(), dbOrder.getStatus());
                return;
            }

            // 3. 检查剩余数量
            BigDecimal remainingVolume = dbOrder.getRemainingVolume();
            if (remainingVolume == null || remainingVolume.compareTo(BigDecimal.ZERO) <= 0) {
                log.warn("订单剩余数量为0或负数，无需退币 - OrderId: {}, RemainingVolume: {}",
                        dbOrder.getId(), remainingVolume);
                // 仍然更新订单状态为已撤单
                dbOrder.setStatus(OrderStatus.CANCELED.getCode());
                dbOrder.setMtime(TimeUtils.now());
                exOrderService.updateById(dbOrder);
                return;
            }

            // 4. 获取交易对配置（获取base和quote）
            ConfigSymbol configSymbol = configSymbolService.getConfigSymbol(dbOrder.getSymbol());
            if (configSymbol == null) {
                log.error("交易对配置不存在 - Symbol: {}, OrderId: {}", dbOrder.getSymbol(), dbOrder.getId());
                return;
            }

            String base = configSymbol.getBase();
            String quote = configSymbol.getQuote();
            if (base == null || quote == null) {
                log.error("交易对配置缺少base或quote - Symbol: {}, OrderId: {}", dbOrder.getSymbol(), dbOrder.getId());
                return;
            }

            // 5. 计算退币数量和币种
            BigDecimal refundAmount;
            String refundSymbol;
            OrderSide orderSide = OrderSide.fromCode(dbOrder.getSide());
            OrderType orderType = OrderType.fromCode(dbOrder.getType());

            if (orderSide == null) {
                log.error("订单方向无效 - OrderId: {}, Side: {}", dbOrder.getId(), dbOrder.getSide());
                return;
            }

            if (orderType == null) {
                log.error("订单类型无效 - OrderId: {}, Type: {}", dbOrder.getId(), dbOrder.getType());
                return;
            }

            if (orderSide.isBuy()) {
                // 买单退quote（计价币）
                refundSymbol = quote;
                if (orderType.isMarket()) {
                    // 市价买：直接退remaining_volume
                    refundAmount = remainingVolume;
                } else {
                    // 限价买：退price * remaining_volume
                    if (dbOrder.getPrice() == null) {
                        log.error("限价买单价格为空 - OrderId: {}", dbOrder.getId());
                        return;
                    }
                    refundAmount = dbOrder.getPrice().multiply(remainingVolume);
                }
            } else {
                // 卖单退base（基础币）
                refundSymbol = base;
                // 市价卖和限价卖：直接退remaining_volume
                refundAmount = remainingVolume;
            }


            // 6. 获取或创建账户
            Account account = accountService.getByUidAndSymbol(dbOrder.getUserId().longValue(), refundSymbol);
            if (account == null) {
                log.error("账户不存在 - Uid: {}, Symbol: {}, OrderId: {}", dbOrder.getUserId(), refundSymbol, dbOrder.getId());
                return;
            }

            // 7. 退还资产：从冻结余额扣除，增加到可用余额（在数据库层面做原子性操作）
            int updateResult = accountService.refundFromFrozenToAvailable(account.getId(), refundAmount);
            if (updateResult <= 0) {
                log.error("撤单退币失败，可能是冻结余额不足 - AccountId: {}, RefundAmount: {}", account.getId(), refundAmount);
                throw new RuntimeException("撤单退币失败，冻结余额不足");
            }
            
            // 8. 更新订单状态为已撤单
            dbOrder.setStatus(OrderStatus.CANCELED.getCode());
            dbOrder.setMtime(TimeUtils.now());
            boolean orderUpdated = exOrderService.updateById(dbOrder);
            if (!orderUpdated) {
                log.error("更新订单状态失败 - OrderId: {}", dbOrder.getId());
                throw new RuntimeException("更新订单状态失败");
            }

            // 9. 记录账户流水
            AccountRecord accountRecord = new AccountRecord();
            accountRecord.setUid(dbOrder.getUserId().longValue());
            accountRecord.setAccountId(account.getId());
            accountRecord.setSymbol(refundSymbol);
            accountRecord.setAmount(refundAmount);
            accountRecord.setSource(Constant.ACCOUNT_RECORD_SOURCE_EX_ORDER);
            accountRecord.setLinkId(dbOrder.getId());
            accountRecord.setCtime(TimeUtils.now());
            accountRecord.setMtime(TimeUtils.now());
            // 使用枚举设置字段
            accountRecord.setType(AccountRecordType.UNFREEZE.getCode());
            accountRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
            accountRecord.setOperateType(AccountRecordOperateType.UNFREEZE.getCode());
            accountRecord.setIsChanges(AccountRecordIsChanges.NO.getCode());

            boolean recordSaved = accountRecordService.save(accountRecord);
            if (!recordSaved) {
                log.error("保存账户流水失败 - OrderId: {}", dbOrder.getId());
                throw new RuntimeException("保存账户流水失败");
            }

        } catch (Exception e) {
            log.error("处理撤单结果失败 - MessageId: {}, OrderId: {}",
                    tradeResult.getMessageId(), takerOrder.getId(), e);
            throw e;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processPendingOrder(TradeResult tradeResult) {
        if (tradeResult == null) {
            log.warn("挂单结果为空，跳过处理");
            return;
        }

        try {
            ExOrder takerOrder = tradeResult.getTakerOrder();
            if (takerOrder == null || takerOrder.getId() == null) {
                log.warn("挂单结果中订单信息为空，跳过处理 - MessageId: {}", tradeResult.getMessageId());
                return;
            }


            // 1. 更新订单状态为挂单（NEW）
            takerOrder.setStatus(OrderStatus.NEW.getCode());
            takerOrder.setMtime(TimeUtils.now());
            
            // 更新订单到数据库
            boolean updated = exOrderService.updateById(takerOrder);
            if (!updated) {
                log.warn("订单状态更新失败 - OrderId: {}", takerOrder.getId());
            }

        } catch (Exception e) {
            log.error("处理挂单结果失败 - MessageId: {}", tradeResult.getMessageId(), e);
            throw e;
        }
    }
}
