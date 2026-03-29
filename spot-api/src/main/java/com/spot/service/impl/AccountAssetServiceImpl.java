package com.spot.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.spot.dto.AccountAssetDto;
import com.spot.dto.FuturesAccountAsset;
import com.spot.entity.Account;
import com.spot.resp.AccountListResp;
import com.spot.resp.AccountOverviewResp;
import com.spot.resp.ApiResultVo;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.rpc.FuturesAccountFeignClient;
import com.spot.service.AccountAssetService;
import com.spot.service.AccountService;
import com.spot.service.ConfigCoinSymbolService;
import com.spot.utils.Constant;
import com.spot.utils.LocalCache;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static com.spot.utils.Constant.ACCOUNT_ASSET_RATE_CACHE;

/**
 * 账户资产服务实现类
 */
@Slf4j
@Service
public class AccountAssetServiceImpl implements AccountAssetService {

    @Autowired
    private AccountService accountService;

    @Autowired
    private ConfigCoinSymbolService configCoinSymbolService;

    @Autowired
    private LocalCache localCache;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired(required = false)
    private FuturesAccountFeignClient futuresAccountFeignClient;

    @Override
    public AccountListResp getUserAssetList(Long uid) {
        if (uid == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        // 查询用户所有账户
        LambdaQueryWrapper<Account> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Account::getUid, uid);
        List<Account> accountList = accountService.list(queryWrapper);

        AccountListResp resp = new AccountListResp();

        if (accountList == null || accountList.isEmpty()) {
            resp.setAssetList(new ArrayList<>());
            resp.setTotalAmount(BigDecimal.ZERO);
            return resp;
        }

        // 使用流处理账户列表
        List<AccountAssetDto> assetList = accountList.stream()
                .filter(account -> account != null && account.getSymbol() != null)
                .map(account -> {
                    BigDecimal available = account.getHotMoney() != null ? account.getHotMoney() : BigDecimal.ZERO;
                    BigDecimal frozen = account.getColdMoney() != null ? account.getColdMoney() : BigDecimal.ZERO;
                    BigDecimal withdraw = account.getWithdrawMoney() != null ? account.getWithdrawMoney() : BigDecimal.ZERO;
                    BigDecimal total = available.add(frozen).add(withdraw);

                    // 如果总余额为0，返回null（后续会被过滤掉）
                    if (total.compareTo(BigDecimal.ZERO) == 0) {
                        return null;
                    }

                    // 获取汇率
                    BigDecimal rate = getRate(account.getSymbol());
                    BigDecimal availableUsdt = BigDecimal.ZERO;
                    BigDecimal frozenUsdt = BigDecimal.ZERO;
                    BigDecimal withdrawUsdt = BigDecimal.ZERO;
                    BigDecimal usdtAmount = BigDecimal.ZERO;

                    // 计算USDT金额
                    if (rate != null && rate.compareTo(BigDecimal.ZERO) > 0) {
                        // 获取USDT的显示精度
                        int precision = getUsdtPrecision();
                        // 计算可用余额的USDT价值
                        availableUsdt = available.multiply(rate).setScale(precision, RoundingMode.DOWN);
                        // 计算冻结余额的USDT价值
                        frozenUsdt = frozen.multiply(rate).setScale(precision, RoundingMode.DOWN);
                        // 计算提现金额的USDT价值
                        withdrawUsdt = withdraw.multiply(rate).setScale(precision, RoundingMode.DOWN);
                        // 计算总余额的USDT价值
                        usdtAmount = total.multiply(rate).setScale(precision, RoundingMode.DOWN);
                    }

                    AccountAssetDto assetDto = new AccountAssetDto();
                    assetDto.setSymbol(account.getSymbol());
                    assetDto.setAvailable(available);
                    assetDto.setFrozen(frozen);
                    assetDto.setWithdraw(withdraw);
                    assetDto.setTotal(total);
                    assetDto.setAvailableUsdt(availableUsdt);
                    assetDto.setFrozenUsdt(frozenUsdt);
                    assetDto.setWithdrawUsdt(withdrawUsdt);
                    assetDto.setUsdtAmount(usdtAmount);
                    assetDto.setRate(rate);

                    return assetDto;
                })
                .filter(assetDto -> assetDto != null)
                .sorted((a, b) -> {
                    // 按USDT金额从大到小排序
                    BigDecimal amountA = a.getUsdtAmount() != null ? a.getUsdtAmount() : BigDecimal.ZERO;
                    BigDecimal amountB = b.getUsdtAmount() != null ? b.getUsdtAmount() : BigDecimal.ZERO;
                    return amountB.compareTo(amountA); // 降序排序
                })
                .collect(Collectors.toList());

        // 计算总金额
        BigDecimal totalAmount = assetList.stream()
                .map(AccountAssetDto::getUsdtAmount)
                .filter(amount -> amount != null && amount.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // 获取USDT的显示精度
        int precision = getUsdtPrecision();
        resp.setAssetList(assetList);
        resp.setTotalAmount(totalAmount.setScale(precision, RoundingMode.DOWN));

        return resp;
    }

    /**
     * 获取币种对USDT的汇率
     * @param symbol 币种符号
     * @return 汇率，如果获取失败返回null
     */
    private BigDecimal getRate(String symbol) {
        if (StringUtils.isBlank(symbol)) {
            return null;
        }

        // USDT固定为1
        if (Constant.COIN_SYMBOL_USDT.equalsIgnoreCase(symbol)) {
            return BigDecimal.ONE;
        }

        BigDecimal rate = ACCOUNT_ASSET_RATE_CACHE.getIfPresent(symbol);
        if (rate == null) {
            String symbolPair = (symbol + Constant.COIN_SYMBOL_USDT).toLowerCase();
            String key = String.format(Constant.REDIS_TICKER_KEY_FORMAT, symbolPair);
            String tickerData = redisTemplate.opsForValue().get(key);
            if (StringUtils.isBlank(tickerData)) {
                return null;
            }

            // 解析JSON数据，获取close字段
            JSONObject tickerJson = JSON.parseObject(tickerData);
            if (tickerJson == null) {
                return null;
            }
            String closePriceStr = tickerJson.getString(Constant.TICKER_CLOSE_FIELD);
            if (StringUtils.isEmpty(closePriceStr)) {
                return null;
            } else {
                try {
                    BigDecimal closePrice = new BigDecimal(closePriceStr);
                    // 验证价格合理性
                    if (closePrice.compareTo(BigDecimal.ZERO) <= 0) {
                        return null;
                    }
                    ACCOUNT_ASSET_RATE_CACHE.put(symbol, closePrice);
                    return closePrice;
                } catch (NumberFormatException e) {
                    log.warn("解析价格失败: symbol={}, closePriceStr={}", symbol, closePriceStr);
                    return null;
                }
            }
        }
        return rate;
    }

    /**
     * 获取USDT的显示精度
     * @return USDT的显示精度，如果获取失败返回默认精度
     */
    private int getUsdtPrecision() {
        try {
            ConfigCoinSymbol usdtConfig = configCoinSymbolService.getConfigCoinSymbol(Constant.COIN_SYMBOL_USDT);
            if (usdtConfig != null && usdtConfig.getShowPrecision() != null && usdtConfig.getShowPrecision() > 0) {
                return usdtConfig.getShowPrecision();
            }
        } catch (Exception e) {
            log.warn("获取USDT精度失败，使用默认精度: {}", e.getMessage());
        }
        return Constant.DEFAULT_PRECISION;
    }

    @Override
    public AccountOverviewResp getUserAssetOverview(Long uid) {
        if (uid == null) {
            throw new IllegalArgumentException("用户ID不能为空");
        }

        AccountOverviewResp resp = new AccountOverviewResp();

        // 1. 获取现货资产
        AccountListResp spotResp = getUserAssetList(uid);
        resp.setSpotAssetList(spotResp.getAssetList() != null ? spotResp.getAssetList() : new ArrayList<>());
        resp.setSpotTotalAmount(spotResp.getTotalAmount() != null ? spotResp.getTotalAmount() : BigDecimal.ZERO);

        // 2. 获取合约资产
        List<AccountAssetDto> futuresAssetList = new ArrayList<>();
        BigDecimal futuresTotalAmount = BigDecimal.ZERO;

        if (futuresAccountFeignClient != null) {
            try {
                ApiResultVo<FuturesAccountAsset> futuresResult = futuresAccountFeignClient.getAccountBalanceByUid(uid);
                if (futuresResult != null && "0".equals(futuresResult.getCode()) && futuresResult.getData() != null) {
                    FuturesAccountAsset futuresAsset = futuresResult.getData();
                    AccountAssetDto assetDto = convertFuturesAssetToDto(futuresAsset);
                    if (assetDto != null && assetDto.getTotal() != null && assetDto.getTotal().compareTo(BigDecimal.ZERO) > 0) {
                        futuresAssetList.add(assetDto);
                    }
                    futuresTotalAmount = calculateFuturesTotalAmount(futuresAssetList);
                } else {
                    log.warn("获取合约账户余额失败 - Uid: {}, Code: {}, Message: {}",
                            uid, futuresResult != null ? futuresResult.getCode() : "null",
                            futuresResult != null ? futuresResult.getMessage() : "null");
                }
            } catch (Exception e) {
                log.error("调用合约账户Feign接口失败 - Uid: {}", uid, e);
            }
        } else {
            log.warn("FuturesAccountFeignClient未配置，跳过获取合约资产");
        }

        resp.setFuturesAssetList(futuresAssetList);
        resp.setFuturesTotalAmount(futuresTotalAmount);

        // 3. 计算总资产（现货 + 合约）
        BigDecimal totalAmount = resp.getSpotTotalAmount().add(resp.getFuturesTotalAmount());
        int precision = getUsdtPrecision();
        resp.setTotalAmount(totalAmount.setScale(precision, RoundingMode.DOWN));

        return resp;
    }

    /**
     * 将合约资产转换为 AccountAssetDto
     */
    private AccountAssetDto convertFuturesAssetToDto(FuturesAccountAsset futuresAsset) {
        if (futuresAsset == null) {
            return null;
        }

        String symbol = futuresAsset.getSymbol();
        if (StringUtils.isBlank(symbol)) {
            return null;
        }

        BigDecimal available = futuresAsset.getAvailable() != null ? futuresAsset.getAvailable() : BigDecimal.ZERO;
        BigDecimal frozen = futuresAsset.getFrozen() != null ? futuresAsset.getFrozen() : BigDecimal.ZERO;
        BigDecimal margin = futuresAsset.getMargin() != null ? futuresAsset.getMargin() : BigDecimal.ZERO;
        BigDecimal total = futuresAsset.getTotal();

        // 如果total为空，计算total = available + frozen + margin
        if (total == null || total.compareTo(BigDecimal.ZERO) == 0) {
            total = available.add(frozen).add(margin);
        }

        // 获取汇率
        BigDecimal rate = getRate(symbol);
        BigDecimal availableUsdt = BigDecimal.ZERO;
        BigDecimal frozenUsdt = BigDecimal.ZERO;
        BigDecimal marginUsdt = BigDecimal.ZERO;
        BigDecimal usdtAmount = BigDecimal.ZERO;

        // 计算USDT金额
        if (rate != null && rate.compareTo(BigDecimal.ZERO) > 0) {
            int precision = getUsdtPrecision();
            availableUsdt = available.multiply(rate).setScale(precision, RoundingMode.DOWN);
            frozenUsdt = frozen.multiply(rate).setScale(precision, RoundingMode.DOWN);
            marginUsdt = margin.multiply(rate).setScale(precision, RoundingMode.DOWN);
            usdtAmount = total.multiply(rate).setScale(precision, RoundingMode.DOWN);
        }

        AccountAssetDto assetDto = new AccountAssetDto();
        assetDto.setSymbol(symbol);
        assetDto.setAvailable(available);
        assetDto.setFrozen(frozen);
        assetDto.setWithdraw(margin); // 使用margin作为withdraw字段
        assetDto.setTotal(total);
        assetDto.setAvailableUsdt(availableUsdt);
        assetDto.setFrozenUsdt(frozenUsdt);
        assetDto.setWithdrawUsdt(marginUsdt);
        assetDto.setUsdtAmount(usdtAmount);
        assetDto.setRate(rate);

        return assetDto;
    }

    /**
     * 计算合约总金额
     */
    private BigDecimal calculateFuturesTotalAmount(List<AccountAssetDto> futuresAssetList) {
        if (futuresAssetList == null || futuresAssetList.isEmpty()) {
            return BigDecimal.ZERO;
        }

        return futuresAssetList.stream()
                .map(AccountAssetDto::getUsdtAmount)
                .filter(amount -> amount != null && amount.compareTo(BigDecimal.ZERO) > 0)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
