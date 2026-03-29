package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.Account;
import com.spot.entity.AccountRecord;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.entity.ExchangeInnerTransfer;
import com.spot.entity.MainnetCoin;
import com.spot.entity.TransactionWithdrawCrypto;
import com.spot.entity.dto.UserHeader;
import com.spot.enums.AccountRecordIsChanges;
import com.spot.enums.AccountRecordOperateType;
import com.spot.enums.AccountRecordStatus;
import com.spot.enums.AccountRecordType;
import com.spot.enums.AccountTransferType;
import com.spot.enums.ApiResultCode;
import com.spot.enums.OperationType;
import com.spot.mapper.AccountMapper;
import com.spot.req.AccountReq;
import com.spot.req.TransferReq;
import com.spot.req.WithdrawReq;
import com.spot.resp.AccountWithdrawResp;
import com.spot.resp.ApiResultVo;
import com.spot.service.*;
import com.spot.utils.Constant;
import com.spot.utils.RequestUtils;
import com.spot.utils.TimeUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import javax.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 账户服务实现类
 */
@Slf4j
@Service
public class AccountServiceImpl extends ServiceImpl<AccountMapper, Account> implements AccountService {

    @Autowired
    private AccountMapper accountMapper;
    private static final Pattern ERC20_ADDRESS_PATTERN = Pattern.compile("^0x[0-9a-fA-F]{40}$");
    private static final Pattern TRC20_ADDRESS_PATTERN = Pattern.compile("^T[1-9A-HJ-NP-Za-km-z]{33}$");
    @Autowired
    private MainnetService mainnetService;
    @Autowired
    private ConfigCoinSymbolService configCoinSymbolService;
    @Autowired
    private WithdrawCryptoService withdrawCryptoService;

    @Autowired
    private com.spot.mapper.TransactionWithdrawCryptoMapper transactionWithdrawCryptoMapper;

    @Autowired
    private WalletCoinSymbolFeeService walletCoinSymbolFeeService;

    @Autowired
    private AccountRecordService accountRecordService;

    @Autowired
    private ExchangeInnerTransferService exchangeInnerTransferService;

    @Autowired(required = false)
    private ValidCodeApiService validCodeApiService;

    @Autowired(required = false)
    private com.spot.rpc.FuturesAccountFeignClient futuresAccountFeignClient;

    @Autowired(required = false)
    private org.springframework.data.redis.core.StringRedisTemplate redisTemplate;

    /**
     * 验证谷歌验证码和邮箱验证码（检查 CMS 验证服务的 Redis 标记）
     *
     * @param userHeader 用户信息
     * @param sceneType 场景类型（如：CryptoWithdraw）
     * @return 验证结果，null 表示验证通过，否则返回错误响应
     */
    private <T> ApiResultVo<T> verifySecurityCodes(UserHeader userHeader, String sceneType) {
        if (userHeader == null) {
            return ApiResultVo.fail(ApiResultCode.USER_NOT_LOGIN.getCode(), ApiResultCode.USER_NOT_LOGIN.getMessage());
        }

        if (redisTemplate == null) {
            log.warn("RedisTemplate 未配置，跳过验证码校验");
            return null;
        }

        Long userId = userHeader.getId();
        String email = userHeader.getEmail();

        if (userId == null) {
            return ApiResultVo.fail(ApiResultCode.USER_NOT_LOGIN.getCode(), ApiResultCode.USER_NOT_LOGIN.getMessage());
        }

        if (StringUtils.isBlank(email)) {
            return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), "用户邮箱不存在");
        }

        // 检查谷歌验证标记：verify:passed:google:{sceneType}:{userId} (不包含email)
        String googleVerifyKey = String.format("verify:passed:google:%s:%d", sceneType, userId);
        Boolean googlePassed = redisTemplate.hasKey(googleVerifyKey);
        
        if (googlePassed == null || !googlePassed) {
            log.warn("谷歌验证未通过或已过期 - userId: {}, sceneType: {}, key: {}", userId, sceneType, googleVerifyKey);
            return ApiResultVo.fail(ApiResultCode.GOOGLE_CODE_ERROR.getCode(), "谷歌验证未通过或已过期，请重新验证");
        }

        // 检查邮箱验证标记：verify:passed:email:{sceneType}:{userId}:{email}
        String emailVerifyKey = String.format("verify:passed:email:%s:%d:%s", sceneType, userId, email.trim());
        Boolean emailPassed = redisTemplate.hasKey(emailVerifyKey);
        
        if (emailPassed == null || !emailPassed) {
            log.warn("邮箱验证未通过或已过期 - userId: {}, email: {}, sceneType: {}, key: {}", userId, email, sceneType, emailVerifyKey);
            return ApiResultVo.fail(ApiResultCode.EMAIL_CODE_ERROR.getCode(), "邮箱验证未通过或已过期，请重新验证");
        }

        // 验证通过后，清除验证标记（一次性使用）
        redisTemplate.delete(googleVerifyKey);
        redisTemplate.delete(emailVerifyKey);
        
        log.info("验证通过并清除标记 - userId: {}, email: {}, sceneType: {}, googleKey: {}, emailKey: {}", 
                userId, email, sceneType, googleVerifyKey, emailVerifyKey);

        return null; // 验证通过
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Account getByUidAndSymbol(Long uid, String symbol) {
        if (uid == null || symbol == null || symbol.trim().isEmpty()) {
            log.warn("查询账户参数无效 - Uid: {}, Symbol: {}", uid, symbol);
            return null;
        }

        // 使用 MyBatis Plus 的 LambdaQueryWrapper 查询
        LambdaQueryWrapper<Account> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(Account::getUid, uid)
                .eq(Account::getSymbol, symbol)
                .last(" LIMIT 1");

        Account account = accountMapper.selectOne(queryWrapper);

        // 如果不存在则新建
        if (account == null) {
            log.info("账户不存在，创建新账户 - Uid: {}, Symbol: {}", uid, symbol);
            account = new Account();
            account.setUid(uid);
            account.setSymbol(symbol);
            account.setHotMoney(BigDecimal.ZERO);
            account.setColdMoney(BigDecimal.ZERO);
            account.setWithdrawMoney(BigDecimal.ZERO);
            account.setCtime(TimeUtils.now());
            account.setMtime(TimeUtils.now());

            int insertResult = baseMapper.insert(account);
            if (insertResult > 0) {
                log.info("✅ 新账户创建成功 - AccountId: {}, Uid: {}, Symbol: {}",
                        account.getId(), uid, symbol);
            } else {
                log.error("❌ 新账户创建失败 - Uid: {}, Symbol: {}", uid, symbol);
                return null;
            }
        }

        return account;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int refundFromFrozenToAvailable(Long accountId, BigDecimal refundAmount) {
        if (accountId == null || refundAmount == null || refundAmount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("撤单退币参数无效 - AccountId: {}, RefundAmount: {}", accountId, refundAmount);
            return 0;
        }

        int updateResult = accountMapper.refundFromFrozenToAvailable(accountId, refundAmount);
        if (updateResult > 0) {
            log.info("✅ 撤单退币成功 - AccountId: {}, RefundAmount: {}", accountId, refundAmount);
        } else {
            log.warn("⚠️ 撤单退币失败，可能是冻结余额不足 - AccountId: {}, RefundAmount: {}", accountId, refundAmount);
        }

        return updateResult;
    }

    @Override
    public int deductFrozenBalance(Long accountId, BigDecimal frozenAmount) {
        return accountMapper.deductFrozenBalance(accountId, frozenAmount);
    }

    @Override
    public int addAvailableBalance(Long accountId, BigDecimal availableAmount) {
        return accountMapper.addAvailableBalance(accountId, availableAmount);
    }

    @Override
    public int addFrozenBalance(Long accountId, BigDecimal frozenAmount) {
        return accountMapper.addFrozenBalance(accountId, frozenAmount);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int freezeFromAvailableToFrozen(Long accountId, BigDecimal freezeAmount) {
        if (accountId == null || freezeAmount == null || freezeAmount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("冻结金额参数无效 - AccountId: {}, FreezeAmount: {}", accountId, freezeAmount);
            return 0;
        }

        int updateResult = accountMapper.freezeFromAvailableToFrozen(accountId, freezeAmount);
        if (updateResult > 0) {
            log.info("✅ 冻结金额成功 - AccountId: {}, FreezeAmount: {}", accountId, freezeAmount);
        } else {
            log.warn("⚠️ 冻结金额失败，可能是可用余额不足 - AccountId: {}, FreezeAmount: {}", accountId, freezeAmount);
        }

        return updateResult;
    }

    @Override
    public int deductAvailableBalance(Long accountId, BigDecimal availableAmount) {
        if (accountId == null || availableAmount == null || availableAmount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("扣除可用余额参数无效 - AccountId: {}, AvailableAmount: {}", accountId, availableAmount);
            return 0;
        }
        int updateResult = accountMapper.deductAvailableBalance(accountId, availableAmount);
        if (updateResult > 0) {
            log.info("✅ 扣除可用余额成功 - AccountId: {}, AvailableAmount: {}", accountId, availableAmount);
        } else {
            log.warn("⚠️ 扣除可用余额失败，可能是可用余额不足 - AccountId: {}, AvailableAmount: {}", accountId, availableAmount);
        }
        return updateResult;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int freezeFromAvailableToWithdraw(Long accountId, BigDecimal withdrawAmount) {
        if (accountId == null || withdrawAmount == null || withdrawAmount.compareTo(BigDecimal.ZERO) <= 0) {
            log.warn("冻结到提现参数无效 - AccountId: {}, WithdrawAmount: {}", accountId, withdrawAmount);
            return 0;
        }
        int updateResult = accountMapper.freezeFromAvailableToWithdraw(accountId, withdrawAmount);
        if (updateResult > 0) {
            log.info("✅ 冻结到提现成功 - AccountId: {}, WithdrawAmount: {}", accountId, withdrawAmount);
        } else {
            log.warn("⚠️ 冻结到提现失败，可能是可用余额不足 - AccountId: {}, WithdrawAmount: {}", accountId, withdrawAmount);
        }
        return updateResult;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApiResultVo<String> innerTransfer(TransferReq req) {
        try {
            // 获取当前用户ID（从请求头）
            HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
            Long uid = RequestUtils.getUserIdFromHeader(request);
            if (uid == null) {
                return ApiResultVo.fail(ApiResultCode.USER_NOT_LOGIN.getCode(), ApiResultCode.USER_NOT_LOGIN.getMessage());
            }

            // 参数校验
            if (req == null || (req.getToUid() == null && StringUtils.isBlank(req.getAddress()))) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), ApiResultCode.PARAMETER_ERROR.getMessage());
            }
            if (req.getAmount() == null || req.getAmount().compareTo(BigDecimal.ZERO) <= 0) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), ApiResultCode.PARAMETER_ERROR.getMessage());
            }
            if (StringUtils.isBlank(req.getSymbol())) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), ApiResultCode.PARAMETER_ERROR.getMessage());
            }

            // 确定目标用户ID
            Long toUid = null;
            if (req.getToUid() != null) {
                toUid = req.getToUid().longValue();
            } else if (StringUtils.isNotBlank(req.getAddress())) {
                // 目前只支持通过 toUid 转账
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), "目标用户必须指定 toUid");
            }

            if (toUid == null) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), "目标用户不能为空");
            }

            // 检查不能自己转给自己
            if (uid.equals(toUid)) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), "不能与自己内部转账");
            }

            // 验证码校验（检查 CMS 验证服务的 Redis 标记）
            UserHeader userHeader = RequestUtils.getUserFromHeader(request);
            ApiResultVo<String> verifyResult = verifySecurityCodes(userHeader, OperationType.CryptoWithdraw.getValue());
            if (verifyResult != null) {
                return verifyResult;
            }

            String symbol = req.getSymbol().toUpperCase();
            BigDecimal amount = req.getAmount();
            LocalDateTime currentTime = TimeUtils.now();

            // 1. 先创建内部转账记录
            ExchangeInnerTransfer innerTransfer = new ExchangeInnerTransfer();
            innerTransfer.setFromUid(uid);
            innerTransfer.setToUid(toUid);
            innerTransfer.setCoinSymbol(symbol);
            innerTransfer.setAmount(amount);
            innerTransfer.setFee(BigDecimal.ZERO); // 内部转账无手续费
            innerTransfer.setStatus(2); // 2表示成功
            innerTransfer.setMeta("内部转账");
            innerTransfer.setCtime(currentTime);
            innerTransfer.setMtime(currentTime);
            exchangeInnerTransferService.save(innerTransfer);
            Long innerTransferId = innerTransfer.getId();

            // 2. 获取或创建发起方账户
            Account fromAccount = getByUidAndSymbol(uid, symbol);
            if (fromAccount == null) {
                return ApiResultVo.fail(ApiResultCode.INSUFFICIENT_BALANCE.getCode(), ApiResultCode.INSUFFICIENT_BALANCE.getMessage());
            }

            // 3. 使用原子操作扣除发起方可用余额
            int deductResult = deductAvailableBalance(fromAccount.getId(), amount);
            if (deductResult <= 0) {
                return ApiResultVo.fail(ApiResultCode.INSUFFICIENT_BALANCE.getCode(), ApiResultCode.INSUFFICIENT_BALANCE.getMessage());
            }

            // 4. 获取或创建接收方账户
            Account toAccount = getByUidAndSymbol(toUid, symbol);
            if (toAccount == null) {
                // 创建新账户
                toAccount = new Account();
                toAccount.setUid(toUid);
                toAccount.setSymbol(symbol);
                toAccount.setHotMoney(BigDecimal.ZERO);
                toAccount.setColdMoney(BigDecimal.ZERO);
                toAccount.setWithdrawMoney(BigDecimal.ZERO);
                toAccount.setCtime(currentTime);
                toAccount.setMtime(currentTime);
                accountMapper.insert(toAccount);
            }

            // 5. 使用原子操作增加接收方可用余额
            int addResult = addAvailableBalance(toAccount.getId(), amount);
            if (addResult <= 0) {
                log.error("增加接收方余额失败 - ToAccountId: {}, Amount: {}", toAccount.getId(), amount);
                throw new RuntimeException("增加接收方余额失败");
            }


            // 6. 创建账户流水记录 - 发起方扣款流水（source 记录内部转账表id）
            createInnerTransferRecord(fromAccount, symbol, amount, AccountRecordOperateType.SUBTRACT, "内部转账-转出", innerTransferId);

            // 7. 创建账户流水记录 - 接收方入账流水（source 记录内部转账表id）
            createInnerTransferRecord(toAccount, symbol, amount, AccountRecordOperateType.ADD, "内部转账-转入", innerTransferId);

            log.info("内部转账成功 - FromUid: {}, ToUid: {}, Symbol: {}, Amount: {}", uid, toUid, symbol, amount);
            return ApiResultVo.success("内部转账成功");
        } catch (Exception e) {
            log.error("内部转账异常, error={}", e.getMessage(), e);
            return ApiResultVo.fail(ApiResultCode.INTERNAL_WITHDRAW_FAILED.getCode(), ApiResultCode.INTERNAL_WITHDRAW_FAILED.getMessage() + ": " + e.getMessage());
        }
    }

    /**
     * 创建内部转账流水记录
     *
     * @param account         账户信息
     * @param symbol          币种符号
     * @param amount          金额
     * @param operateType     操作类型
     * @param remark          备注
     * @param innerTransferId 内部转账表ID（作为source）
     */
    private void createInnerTransferRecord(Account account, String symbol, BigDecimal amount, AccountRecordOperateType operateType, String remark, Long innerTransferId) {
        AccountRecord record = new AccountRecord();
        record.setUid(account.getUid());
        record.setAccountId(account.getId());
        record.setSource(Constant.ACCOUNT_RECORD_SOURCE_INNER_TRANSFER); // source 记录内部转账表id
        record.setAmount(amount);
        record.setSymbol(symbol);
        record.setType(AccountRecordType.INTERNAL_WITHDRAW.getCode());
        record.setOperateType(operateType.getCode());
        record.setStatus(AccountRecordStatus.COMPLETED.getCode());
        record.setIsChanges(AccountRecordIsChanges.YES.getCode()); // 内部转账有总金额变动
        record.setRemark(remark);
        record.setLinkId(innerTransferId); // 关联内部转账表ID
        record.setCtime(TimeUtils.now());
        record.setMtime(TimeUtils.now());
        accountRecordService.save(record);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApiResultVo<AccountWithdrawResp> doWithdraw(WithdrawReq req) {
        try {
            HttpServletRequest request = ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
            Long uid = RequestUtils.getUserIdFromHeader(request);
            if (uid == null)
                return ApiResultVo.fail(ApiResultCode.USER_NOT_LOGIN.getCode(), ApiResultCode.USER_NOT_LOGIN.getMessage());
            if (req.getSymbol() == null || req.getAddressId() == null || req.getAmount() == null || req.getMainnet() == null) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), ApiResultCode.PARAMETER_ERROR.getMessage());
            }
            String symbol = req.getSymbol().toUpperCase();
            String originSymbol = req.getSymbol();
            BigDecimal amount = new BigDecimal(req.getAmount());
            if (amount.compareTo(BigDecimal.ZERO) <= 0)
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), ApiResultCode.PARAMETER_ERROR.getMessage());

            // 地址格式校验
            if (!isWithdrawAddressValidByMainnet(req.getMainnet(), req.getAddressId())) {
                return ApiResultVo.fail(ApiResultCode.WITHDRAW_ADDRESS_FORMAT_ERROR.getCode(), ApiResultCode.WITHDRAW_ADDRESS_FORMAT_ERROR.getMessage());
            }

            // 查询主网配置
            MainnetCoin coinMainnet = mainnetService.findByCoinSymbolAndMainnet(symbol, req.getMainnet());
            if (coinMainnet == null) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), "主网配置不存在");
            }

            // 获取手续费
            BigDecimal fee = coinMainnet.getWithdrawFee();

            // 验证码校验（检查 CMS 验证服务的 Redis 标记）
            UserHeader userHeader = RequestUtils.getUserFromHeader(request);
            ApiResultVo<AccountWithdrawResp> verifyResult = verifySecurityCodes(userHeader, OperationType.CryptoWithdraw.getValue());
            if (verifyResult != null) {
                return verifyResult;
            }

            // 币种数据校验
            ConfigCoinSymbol configCoinSymbol = configCoinSymbolService.getByCoinSymbol(symbol);
            if (configCoinSymbol == null || configCoinSymbol.getWithdrawOpen() == null || configCoinSymbol.getWithdrawOpen() == 0) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), "币种不支持提现");
            }

            // 精度处理
            if (configCoinSymbol.getShowPrecision() != null && configCoinSymbol.getShowPrecision() > 8) {
                int p = configCoinSymbol.getShowPrecision();
                if (new BigDecimal(req.getAmount()).scale() > p) {
                    amount = amount.setScale(p, RoundingMode.DOWN);
                }
            }

            // 检查余额并锁定账户行
            Account account = getByUidAndSymbol(uid, originSymbol);
            if (account == null) {
                return ApiResultVo.fail(ApiResultCode.INSUFFICIENT_BALANCE.getCode(), ApiResultCode.INSUFFICIENT_BALANCE.getMessage());
            }

            // 检查可用余额是否足够
            if (account.getHotMoney() == null || account.getHotMoney().compareTo(amount) < 0) {
                return ApiResultVo.fail(ApiResultCode.INSUFFICIENT_BALANCE.getCode(), ApiResultCode.INSUFFICIENT_BALANCE.getMessage());
            }

            // 提现限额检查（只验证 mainnet_coin 的限额）
            ApiResultVo<AccountWithdrawResp> limitCheckResult = checkWithdrawLimits(uid, symbol, amount, coinMainnet);
            if (limitCheckResult != null && !Constant.API_SUCCESS_CODE.equals(limitCheckResult.getCode())) {
                return limitCheckResult;
            }

            // need amount = amount - fee
            BigDecimal needAmount = amount.subtract(fee);
            if (needAmount.compareTo(BigDecimal.ZERO) < 0) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), ApiResultCode.PARAMETER_ERROR.getMessage());
            }

            LocalDateTime currentTime = TimeUtils.now();

            // 1. 先创建提现记录
            TransactionWithdrawCrypto withdraw = new TransactionWithdrawCrypto();
            withdraw.setUid(uid.intValue());
            withdraw.setSymbol(originSymbol);
            withdraw.setWalletSymbol(originSymbol);
            withdraw.setAmount(needAmount);
            withdraw.setFee(fee);
            withdraw.setRealFee(BigDecimal.ZERO);
            withdraw.setPayAmount(BigDecimal.ZERO);
            withdraw.setCreatedAt(currentTime);
            withdraw.setMainnet(req.getMainnet());
            withdraw.setAddressTo(req.getAddressId());
            withdraw.setMainCoinType(Integer.valueOf(coinMainnet.getMainCoinType()));
            withdraw.setCoinType(coinMainnet.getCoinType());
            withdraw.setStatus(0); // NOT_CHECK
            transactionWithdrawCryptoMapper.insert(withdraw);
            Long withdrawId = withdraw.getId() != null ? withdraw.getId().longValue() : null;
            if (withdrawId == null) {
                log.error("创建提现记录失败 - Uid: {}, Symbol: {}, Amount: {}", uid, originSymbol, amount);
                throw new RuntimeException("创建提现记录失败");
            }

            // 2. 使用原子操作从可用余额转到提现金额
            int freezeResult = freezeFromAvailableToWithdraw(account.getId(), amount);
            if (freezeResult <= 0) {
                log.error("冻结到提现失败 - AccountId: {}, Amount: {}", account.getId(), amount);
                throw new RuntimeException("冻结到提现失败，可能是可用余额不足");
            }

            // 3. 创建账户流水记录 - 提现申请（source 为提现记录表，linkId 为提现 id）
            AccountRecord withdrawRecord = new AccountRecord();
            withdrawRecord.setUid(uid);
            withdrawRecord.setAccountId(account.getId());
            withdrawRecord.setSource(Constant.ACCOUNT_RECORD_SOURCE_WITHDRAW);
            withdrawRecord.setAmount(amount);
            withdrawRecord.setSymbol(originSymbol);
            withdrawRecord.setType(AccountRecordType.WITHDRAW_APPLY.getCode());
            withdrawRecord.setOperateType(AccountRecordOperateType.FREEZE.getCode()); // 冻结操作
            withdrawRecord.setStatus(AccountRecordStatus.COMPLETED.getCode());
            withdrawRecord.setIsChanges(AccountRecordIsChanges.NO.getCode()); // 冻结操作无总金额变动
            withdrawRecord.setRemark("提现申请");
            withdrawRecord.setLinkId(withdrawId);
            withdrawRecord.setCtime(currentTime);
            withdrawRecord.setMtime(currentTime);
            accountRecordService.save(withdrawRecord);

            AccountWithdrawResp resp = new AccountWithdrawResp();
            resp.setApplyTime(currentTime.toString());
            resp.setApplyTimeTime(System.currentTimeMillis());
            resp.setCoinSymbol(originSymbol);
            resp.setAmount(needAmount);
            resp.setAddress(req.getAddressId());
            resp.setLabel("");
            return ApiResultVo.success(resp);
        } catch (Exception e) {
            log.error("提现异常, error={}", e.getMessage(), e);
            return ApiResultVo.fail(ApiResultCode.WITHDRAW_FAILED.getCode(), ApiResultCode.WITHDRAW_FAILED.getMessage() + ": " + e.getMessage());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public ApiResultVo<String> accountTransfer(AccountReq req) throws Exception {
        try {
            HttpServletRequest request = ((org.springframework.web.context.request.ServletRequestAttributes) org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()).getRequest();
            Long uid = RequestUtils.getUserIdFromHeader(request);
            if (uid == null) {
                return ApiResultVo.fail(ApiResultCode.USER_NOT_LOGIN.getCode(), ApiResultCode.USER_NOT_LOGIN.getMessage());
            }
            if (req.getCoinSymbol() == null || req.getTransferType() == null || req.getAmount() == null) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), ApiResultCode.PARAMETER_ERROR.getMessage());
            }
            String coin = req.getCoinSymbol().toUpperCase();
            BigDecimal amount = new BigDecimal(req.getAmount());
            if (amount.compareTo(BigDecimal.ZERO) <= 0) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), ApiResultCode.PARAMETER_ERROR.getMessage());
            }

            LocalDateTime currentTime = TimeUtils.now();

            // 根据转账类型获取枚举
            AccountTransferType transferType = AccountTransferType.fromRequestType(req.getTransferType());
            if (transferType == null) {
                return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), "Unsupported transferType");
            }

            if (AccountTransferType.WALLET_TO_CONTRACT.equals(transferType)) {
                // 现货账户转合约账户：从现货账户扣除
                Account account = getByUidAndSymbol(uid, coin);
                if (account == null) {
                    return ApiResultVo.fail(ApiResultCode.INSUFFICIENT_BALANCE.getCode(), ApiResultCode.INSUFFICIENT_BALANCE.getMessage());
                }

                // 使用原子操作扣除可用余额
                int deductResult = deductAvailableBalance(account.getId(), amount);
                if (deductResult <= 0) {
                    return ApiResultVo.fail(ApiResultCode.INSUFFICIENT_BALANCE.getCode(), ApiResultCode.INSUFFICIENT_BALANCE.getMessage());
                }

                // 创建账户流水记录 - 转出
                createAccountTransferRecord(account, coin, amount, AccountRecordType.TRANSFER_OUT, AccountRecordOperateType.SUBTRACT, transferType.getDescription(), 0L);

                // 调用 futures 转账接口
                if (futuresAccountFeignClient != null) {
                    try {
                        com.spot.req.FuturesTransferReq futuresTransferReq = new com.spot.req.FuturesTransferReq();
                        futuresTransferReq.setTransferType(transferType.getFuturesType());
                        futuresTransferReq.setCoinSymbol(coin);
                        futuresTransferReq.setAmount(amount);
                        futuresTransferReq.setUnionId(String.valueOf(System.currentTimeMillis())); // 使用时间戳作为业务ID

                        ApiResultVo<String> futuresResult = futuresAccountFeignClient.transfer(futuresTransferReq);
                        if (futuresResult == null || !Constant.API_SUCCESS_CODE.equals(futuresResult.getCode())) {
                            log.error("调用 futures 转账接口失败 - Uid: {}, TransferType: {}, Symbol: {}, Amount: {}, Result: {}", 
                                    uid, req.getTransferType(), coin, amount, futuresResult != null ? futuresResult.getMessage() : "响应为空");
                            throw new RuntimeException("调用 futures 转账接口失败: " + (futuresResult != null ? futuresResult.getMessage() : "响应为空"));
                        }
                        log.info("调用 futures 转账接口成功 - Uid: {}, TransferType: {}, Symbol: {}, Amount: {}", 
                                uid, req.getTransferType(), coin, amount);
                    } catch (Exception e) {
                        log.error("调用 futures 转账接口异常 - Uid: {}, TransferType: {}, Symbol: {}, Amount: {}", 
                                uid, req.getTransferType(), coin, amount, e);
                        throw new RuntimeException("调用 futures 转账接口异常: " + e.getMessage(), e);
                    }
                } else {
                    log.warn("FuturesAccountFeignClient 未配置，跳过 futures 转账接口调用");
                }

            } else if (AccountTransferType.CONTRACT_TO_WALLET.equals(transferType)) {
                // 增加到现货账户
                Account account = getByUidAndSymbol(uid, coin);
                if (account == null) {
                    // 创建新账户
                    account = new Account();
                    account.setUid(uid);
                    account.setSymbol(coin);
                    account.setHotMoney(BigDecimal.ZERO);
                    account.setColdMoney(BigDecimal.ZERO);
                    account.setWithdrawMoney(BigDecimal.ZERO);
                    account.setCtime(currentTime);
                    account.setMtime(currentTime);
                    accountMapper.insert(account);
                }

                // 使用原子操作增加可用余额
                int addResult = addAvailableBalance(account.getId(), amount);
                if (addResult <= 0) {
                    log.error("增加现货账户余额失败 - AccountId: {}, Amount: {}", account.getId(), amount);
                    throw new RuntimeException("增加现货账户余额失败");
                }

                // 创建账户流水记录 - 转入
                createAccountTransferRecord(account, coin, amount, AccountRecordType.TRANSFER_IN, AccountRecordOperateType.ADD, transferType.getDescription(), 0L);
                // 合约账户转现货账户：先调用 futures 转账接口，再增加现货账户余额
                if (futuresAccountFeignClient != null) {
                    try {
                        com.spot.req.FuturesTransferReq futuresTransferReq = new com.spot.req.FuturesTransferReq();
                        futuresTransferReq.setTransferType(transferType.getFuturesType());
                        futuresTransferReq.setCoinSymbol(coin);
                        futuresTransferReq.setAmount(amount);
                        futuresTransferReq.setUnionId(String.valueOf(System.currentTimeMillis())); // 使用时间戳作为业务ID

                        ApiResultVo<String> futuresResult = futuresAccountFeignClient.transfer(futuresTransferReq);
                        if (futuresResult == null || !Constant.API_SUCCESS_CODE.equals(futuresResult.getCode())) {
                            log.error("调用 futures 转账接口失败 - Uid: {}, TransferType: {}, Symbol: {}, Amount: {}, Result: {}",
                                    uid, req.getTransferType(), coin, amount, futuresResult != null ? futuresResult.getMessage() : "响应为空");
                            throw new RuntimeException("调用 futures 转账接口失败: " + (futuresResult != null ? futuresResult.getMessage() : "响应为空"));
                        }
                        log.info("调用 futures 转账接口成功 - Uid: {}, TransferType: {}, Symbol: {}, Amount: {}",
                                uid, req.getTransferType(), coin, amount);
                    } catch (Exception e) {
                        log.error("调用 futures 转账接口异常 - Uid: {}, TransferType: {}, Symbol: {}, Amount: {}",
                                uid, req.getTransferType(), coin, amount, e);
                        throw new RuntimeException("调用 futures 转账接口异常: " + e.getMessage(), e);
                    }
                } else {
                    log.warn("FuturesAccountFeignClient 未配置，跳过 futures 转账接口调用");
                }
            }

            log.info("账户划转成功 - Uid: {}, TransferType: {}, Symbol: {}, Amount: {}", uid, req.getTransferType(), coin, amount);
            return ApiResultVo.success("划转成功");
        } catch (Exception e) {
            log.error("账户划转异常, error={}", e.getMessage(), e);
            return ApiResultVo.fail(ApiResultCode.TRANSFER_FAILED.getCode(), ApiResultCode.TRANSFER_FAILED.getMessage() + ": " + e.getMessage());
        }
    }

    /**
     * 创建账户划转流水记录
     *
     * @param account     账户信息
     * @param symbol      币种符号
     * @param amount      金额
     * @param type        流水类型
     * @param operateType 操作类型
     * @param remark      备注
     * @param linkId      关联ID（可选）
     */
    private void createAccountTransferRecord(Account account, String symbol, BigDecimal amount, AccountRecordType type, AccountRecordOperateType operateType, String remark, Long linkId) {
        AccountRecord record = new AccountRecord();
        record.setUid(account.getUid());
        record.setAccountId(account.getId());
        record.setSource(Constant.ACCOUNT_RECORD_SOURCE_ACCOUNT_TRANSFER); // 账户划转来源
        record.setAmount(amount);
        record.setSymbol(symbol);
        record.setType(type.getCode());
        record.setOperateType(operateType.getCode());
        record.setStatus(AccountRecordStatus.COMPLETED.getCode());
        record.setIsChanges(AccountRecordIsChanges.YES.getCode()); // 账户划转有总金额变动
        record.setRemark(remark);
        record.setLinkId(linkId);
        record.setCtime(TimeUtils.now());
        record.setMtime(TimeUtils.now());
        accountRecordService.save(record);
    }

    private boolean isWithdrawAddressValidByMainnet(String mainnet, String address) {
        if (StringUtils.isBlank(mainnet) || StringUtils.isBlank(address)) {
            return false;
        }
        String net = StringUtils.trimToEmpty(mainnet).toUpperCase(Locale.ROOT);
        if (net.contains("ERC20") || "BEP-20".equals(net)) {
            return isValidErc20Address(address);
        }
        if (net.contains("TRC20")) {
            return isValidTrc20Address(address);
        }
        // 其它网络暂不做规则限制，保持原有逻辑
        return true;
    }

    private boolean isValidErc20Address(String address) {
        // 以太坊地址：0x + 40位十六进制
        return ERC20_ADDRESS_PATTERN.matcher(StringUtils.trimToEmpty(address)).matches();
    }

    private boolean isValidTrc20Address(String address) {
        // TRON 地址（Base58Check）一般为 34 位，以 T 开头
        return TRC20_ADDRESS_PATTERN.matcher(StringUtils.trimToEmpty(address)).matches();
    }

    /**
     * 检查提现限额（只验证 mainnet_coin 的限额）
     *
     * @param uid 用户ID
     * @param symbol 币种符号
     * @param amount 提现金额
     * @param mainnetCoin 主网币种配置
     * @return 检查结果，如果通过则返回null，否则返回错误响应
     */
    private ApiResultVo<AccountWithdrawResp> checkWithdrawLimits(Long uid, String symbol, BigDecimal amount, MainnetCoin mainnetCoin) {
        if (mainnetCoin == null) {
            return ApiResultVo.fail(ApiResultCode.PARAMETER_ERROR.getCode(), "主网配置不存在");
        }

        // 1. 检查单次最大提现金额
        if (mainnetCoin.getWithdrawMax() != null && mainnetCoin.getWithdrawMax().compareTo(BigDecimal.ZERO) > 0) {
            if (amount.compareTo(mainnetCoin.getWithdrawMax()) > 0) {
                return ApiResultVo.fail(ApiResultCode.WITHDRAW_MAX_AMOUNT_EXCEEDED.getCode(),
                        ApiResultCode.WITHDRAW_MAX_AMOUNT_EXCEEDED.getMessage() + "，最大金额：" + mainnetCoin.getWithdrawMax().stripTrailingZeros().toPlainString());
            }
        }

        // 2. 检查最小提现金额
        BigDecimal withdrawMin = mainnetCoin.getWithdrawMin();
        if (withdrawMin == null || withdrawMin.compareTo(BigDecimal.ZERO) <= 0) {
            withdrawMin = new BigDecimal("0.01"); // 默认最小提币限制为0.01
        }
        if (amount.compareTo(withdrawMin) < 0) {
            return ApiResultVo.fail(ApiResultCode.WITHDRAW_MIN_AMOUNT_NOT_MET.getCode(),
                    ApiResultCode.WITHDRAW_MIN_AMOUNT_NOT_MET.getMessage() + "，最小金额：" + withdrawMin.stripTrailingZeros().toPlainString());
        }

        // 3. 检查每日最大提现金额
        BigDecimal withdrawMaxDay = mainnetCoin.getWithdrawMaxDay();
        
        // 如果配置了每日限额，则检查当日已提现金额
        if (withdrawMaxDay != null && withdrawMaxDay.compareTo(BigDecimal.ZERO) > 0) {
            // 查询当日已提现金额（包括提现和内部转账）
            BigDecimal todayWithdrawAmount = getTodayWithdrawAmount(uid, symbol);
            BigDecimal totalAmount = todayWithdrawAmount.add(amount);
            if (totalAmount.compareTo(withdrawMaxDay) > 0) {
                BigDecimal remaining = withdrawMaxDay.subtract(todayWithdrawAmount);
                if (remaining.compareTo(BigDecimal.ZERO) < 0) {
                    remaining = BigDecimal.ZERO;
                }
                return ApiResultVo.fail(ApiResultCode.WITHDRAW_MAX_DAY_EXCEEDED.getCode(),
                        ApiResultCode.WITHDRAW_MAX_DAY_EXCEEDED.getMessage() + "，每日限额：" + withdrawMaxDay.stripTrailingZeros().toPlainString() +
                                "，今日已提现：" + todayWithdrawAmount.stripTrailingZeros().toPlainString() +
                                "，剩余可提现：" + remaining.stripTrailingZeros().toPlainString());
            }
        }

        return null; // 检查通过
    }

    /**
     * 查询用户当日已提现金额（包括提现和内部转账）
     *
     * @param uid 用户ID
     * @param symbol 币种符号
     * @return 当日已提现金额
     */
    private BigDecimal getTodayWithdrawAmount(Long uid, String symbol) {
        BigDecimal totalAmount = BigDecimal.ZERO;

        // 获取今日开始和结束时间（UTC）
        LocalDateTime todayStart = LocalDate.now(ZoneOffset.UTC).atStartOfDay();
        LocalDateTime todayEnd = LocalDate.now(ZoneOffset.UTC).atTime(LocalTime.MAX);

        // 1. 查询当日提现金额（状态为：0-NOT_CHECK, 1-PENDING, 3-PROCESSING, 5-SUCCESS）
        LambdaQueryWrapper<TransactionWithdrawCrypto> withdrawWrapper = new LambdaQueryWrapper<>();
        withdrawWrapper.eq(TransactionWithdrawCrypto::getUid, uid.intValue())
                .eq(TransactionWithdrawCrypto::getSymbol, symbol)
                .in(TransactionWithdrawCrypto::getStatus, 0, 1, 3, 5)
                .between(TransactionWithdrawCrypto::getCreatedAt, todayStart, todayEnd);
        List<TransactionWithdrawCrypto> withdrawList = transactionWithdrawCryptoMapper.selectList(withdrawWrapper);
        if (withdrawList != null && !withdrawList.isEmpty()) {
            for (TransactionWithdrawCrypto withdraw : withdrawList) {
                BigDecimal withdrawAmount = withdraw.getAmount() != null ? withdraw.getAmount() : BigDecimal.ZERO;
                BigDecimal withdrawFee = withdraw.getFee() != null ? withdraw.getFee() : BigDecimal.ZERO;
                totalAmount = totalAmount.add(withdrawAmount).add(withdrawFee);
            }
        }

        // 2. 查询当日内部转账金额（状态为：1-成功, 2-成功）
        LambdaQueryWrapper<ExchangeInnerTransfer> innerTransferWrapper = new LambdaQueryWrapper<>();
        innerTransferWrapper.eq(ExchangeInnerTransfer::getFromUid, uid)
                .eq(ExchangeInnerTransfer::getCoinSymbol, symbol)
                .in(ExchangeInnerTransfer::getStatus, 1, 2)
                .between(ExchangeInnerTransfer::getCtime, todayStart, todayEnd);
        List<ExchangeInnerTransfer> innerTransferList = exchangeInnerTransferService.list(innerTransferWrapper);
        if (innerTransferList != null && !innerTransferList.isEmpty()) {
            for (ExchangeInnerTransfer innerTransfer : innerTransferList) {
                BigDecimal innerAmount = innerTransfer.getAmount() != null ? innerTransfer.getAmount() : BigDecimal.ZERO;
                totalAmount = totalAmount.add(innerAmount);
            }
        }

        return totalAmount;
    }
}
