package com.spot.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.spot.entity.ConfigCoinSymbol;
import com.spot.entity.MainnetCoin;
import com.spot.entity.UserDepositAddr;
import com.spot.enums.ApiResultCode;
import com.spot.enums.OpenStatus;
import com.spot.enums.UserDepositAddrStatus;
import com.spot.enums.UserDepositAddrType;
import com.spot.mapper.UserDepositAddrMapper;
import com.spot.req.GetDepositAddressReq;
import com.spot.resp.ApiResultVo;
import com.spot.resp.GetDepositAddressResp;
import com.spot.service.ConfigCoinSymbolService;
import com.spot.service.MainnetService;
import com.spot.service.UdunAddressService;
import com.spot.service.UserDepositAddrService;
import com.spot.utils.Constant;
import com.spot.utils.RequestUtils;
import com.spot.utils.RsaCryptoUtil;
import com.spot.utils.TimeUtils;
import com.spot.utils.ZxingUtils;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * 用户充值地址服务实现类
 */
@Slf4j
@Service
public class UserDepositAddrServiceImpl extends ServiceImpl<UserDepositAddrMapper, UserDepositAddr> implements UserDepositAddrService {

    @Autowired
    private UserDepositAddrMapper userDepositAddrMapper;

    @Autowired
    private MainnetService mainnetService;

    @Autowired
    private ConfigCoinSymbolService configCoinSymbolService;

    @Autowired(required = false)
    private RsaCryptoUtil rsaCryptoUtil;

    @Autowired(required = false)
    private UdunAddressService udunAddressService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public GetDepositAddressResp getDepositAddress(GetDepositAddressReq req) {
        try {
            // 1. 获取当前用户ID
            HttpServletRequest request = ((org.springframework.web.context.request.ServletRequestAttributes) 
                    org.springframework.web.context.request.RequestContextHolder.getRequestAttributes()).getRequest();
            Long uid = RequestUtils.getUserIdFromHeaderOrThrow(request);

            String symbol = req.getSymbol();
            String mainnet = req.getMainnet();

            if (StringUtils.isBlank(symbol) || StringUtils.isBlank(mainnet)) {
                throw new IllegalArgumentException("币种和主网不能为空");
            }

            symbol = symbol.toUpperCase();
            mainnet = mainnet.toUpperCase();

            // 2. 查询主网币种配置
            MainnetCoin mainnetCoin = mainnetService.findByCoinSymbolAndMainnet(symbol, mainnet);
            if (mainnetCoin == null) {
                throw new IllegalArgumentException("主网配置不存在");
            }

            // 3. 查询币种配置，验证充值是否开启
            ConfigCoinSymbol coinSymbol = configCoinSymbolService.getByCoinSymbol(symbol);
            if (coinSymbol == null) {
                throw new IllegalArgumentException("币种不存在");
            }
            if (coinSymbol.getDepositOpen() == null || !OpenStatus.OPEN.getCode().equals(coinSymbol.getDepositOpen())) {
                throw new IllegalArgumentException("该币种未开放充值");
            }

            // 4. 查询用户是否已有充值地址
            List<UserDepositAddr> userDepositAddrs = userDepositAddrMapper.selectDepositAddressesV3(uid, mainnet);
            
            String addressStr = "";
            boolean needCreateNewAddress = false;

            if (userDepositAddrs != null && !userDepositAddrs.isEmpty()) {
                // 地址已存在，使用现有地址
                UserDepositAddr userDepositAddr = userDepositAddrs.get(0);
                // 解密地址
                if (rsaCryptoUtil != null) {
                    try {
                        addressStr = rsaCryptoUtil.decrypt(userDepositAddr.getAddress());
                        log.info("充值地址RSA解密成功: userId={}, symbol={}, mainnet={}", uid, symbol, mainnet);
                    } catch (Exception e) {
                        log.warn("充值地址RSA解密失败，尝试使用原始地址: userId={}, symbol={}, mainnet={}, error={}", 
                                uid, symbol, mainnet, e.getMessage());
                        // 兼容未加密的旧数据，直接使用原地址
                        addressStr = userDepositAddr.getAddress();
                    }
                } else {
                    // 如果 RsaCryptoUtil 未配置，直接使用原始地址（兼容未加密数据）
                    addressStr = userDepositAddr.getAddress();
                    log.warn("RsaCryptoUtil 未配置，使用原始地址: userId={}, symbol={}, mainnet={}", uid, symbol, mainnet);
                }
            } else {
                // 地址不存在，需要创建新地址
                needCreateNewAddress = true;
            }

            // 5. 创建新地址（如果需要）
            if (needCreateNewAddress) {
                if (udunAddressService == null) {
                    throw new RuntimeException("UdunAddressService 未配置，无法创建充值地址");
                }
                if (rsaCryptoUtil == null) {
                    throw new RuntimeException("RsaCryptoUtil 未配置，无法加密充值地址");
                }

                log.info("开始创建充值地址: userId={}, symbol={}, mainnet={}, coinType={}, mainCoinType={}", 
                        uid, symbol, mainnet, mainnetCoin.getCoinType(), mainnetCoin.getMainCoinType());

                // 调用Udun创建地址（返回加密地址），使用mainnet_coin表中的mainCoinType
                if (StringUtils.isBlank(mainnetCoin.getMainCoinType())) {
                    throw new RuntimeException("主币类型不能为空，请检查mainnet_coin表配置");
                }
                String encryptedAddress = udunAddressService.createUserDepositAddress(mainnetCoin.getMainCoinType());
                if (StringUtils.isEmpty(encryptedAddress)) {
                    throw new RuntimeException("创建充值地址失败：Udun返回空地址");
                }

                // 解密地址用于验证和返回
                try {
                    addressStr = rsaCryptoUtil.decrypt(encryptedAddress);
                    log.info("充值地址创建并解密成功: userId={}, symbol={}, mainnet={}", uid, symbol, mainnet);
                } catch (Exception e) {
                    log.error("解密新创建的充值地址失败: userId={}, symbol={}, mainnet={}", uid, symbol, mainnet, e);
                    throw new RuntimeException("解密充值地址失败: " + e.getMessage(), e);
                }

                // 保存加密地址到数据库
                UserDepositAddr userDepositAddr = new UserDepositAddr();
                userDepositAddr.setAddress(encryptedAddress);
                userDepositAddr.setMainnet(mainnet);
                userDepositAddr.setType(UserDepositAddrType.NORMAL.getCode());
                userDepositAddr.setStatus(UserDepositAddrStatus.ENABLED.getCode());
                userDepositAddr.setMainCoinType(mainnetCoin.getMainCoinType());
                userDepositAddr.setUid(uid.intValue());
                userDepositAddr.setSymbol(symbol);
                userDepositAddr.setCtime(TimeUtils.now());
                userDepositAddr.setAddressHash(generateAddressHash(addressStr));
                userDepositAddrMapper.insert(userDepositAddr);
                
                log.info("创建充值地址成功并保存到数据库: userId={}, symbol={}, mainnet={}, addressHash={}", 
                        uid, symbol, mainnet, userDepositAddr.getAddressHash());
            }

            // 6. 处理地址格式（带下划线的币种，取下划线之前的部分）
            String address = addressStr.contains("_") ? addressStr.substring(0, addressStr.indexOf("_")) : addressStr;
            String memo = "";
            if (addressStr.contains("_")) {
                memo = addressStr.substring(addressStr.indexOf("_") + 1);
            }

            // 7. 生成二维码
            String addressQrCode = getQrCode(address);

            // 8. 构建响应
            return GetDepositAddressResp.builder()
                    .depositConfirm(coinSymbol.getDepositConfirm())
                    .addressStr(address)
                    .memo(memo)
                    .addressQrCode(addressQrCode)
                    .coinSymbol(coinSymbol)
                    .build();

        } catch (Exception e) {
            log.error("获取充值地址失败 - symbol: {}, mainnet: {}", req.getSymbol(), req.getMainnet(), e);
            throw new RuntimeException("获取充值地址失败: " + e.getMessage(), e);
        }
    }

    @Override
    public List<UserDepositAddr> findByAddressHash(String addressHash, String mainCoinType) {
        return userDepositAddrMapper.findByAddressHash(addressHash, mainCoinType);
    }

    /**
     * 获取base64编码的二维码
     *
     * @param address 地址
     * @return Base64编码的二维码图片字符串（data:image/png;base64,格式）
     */
    private String getQrCode(String address) {
        try {
            String qrStr = ZxingUtils.getQRCodeImge(address, 200);
            if (qrStr == null) {
                log.warn("生成二维码失败: address={}", address);
                return "";
            }
            return "data:image/png;base64," + qrStr;
        } catch (Exception e) {
            log.error("生成二维码异常: address={}", address, e);
            return "";
        }
    }

    /**
     * 生成地址的SHA256哈希值（用于索引）
     *
     * @param address 明文地址
     * @return 哈希值（十六进制字符串）
     */
    private String generateAddressHash(String address) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(address.toLowerCase().getBytes(StandardCharsets.UTF_8));

            // 转换为十六进制字符串
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == Constant.HEX_CHAR_LENGTH) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            log.error("生成地址哈希失败", e);
            return null;
        }
    }
}
