package com.spot.service;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.spot.utils.Constant;
import com.spot.utils.RsaCryptoUtil;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.UUID;

/**
 * Udun地址服务类
 * 用于调用Udun API创建用户充值地址
 */
@Slf4j
@Service
public class UdunAddressService {

    // Udun API配置
    @Value("${udun.exist:}")
    private String UDUN_EXIST_URL;
    
    @Value("${udun.create:}")
    private String UDUN_API_URL;
    
    @Value("${udun.withdraw:}")
    private String UDUN_WITHDRAW_URL;
    
    @Value("${udun.merchantId:}")
    private String MERCHANT_ID;
    
    @Value("${udun.merchantKey:}")
    private String API_KEY;
    
    @Value("${udun.callUrl:}")
    private String CALLBACK_URL;

    @Autowired(required = false)
    private RsaCryptoUtil rsaCryptoUtil;

    @Autowired(required = false)
    private RestTemplate restTemplate;

    /**
     * 校验充值地址是否存在
     * @param mainCoinType 主币类型（从mainnet_coin表获取）
     * @param address 地址
     * @return 校验响应
     */
    public UdunResponse existAddress(String mainCoinType, String address) {
        try {
            if (StringUtils.isBlank(UDUN_EXIST_URL)) {
                log.warn("Udun校验地址接口未配置");
                return new UdunResponse(false, "Udun校验地址接口未配置");
            }

            log.info("开始校验充值地址是否存在: mainCoinType={}, address={}", mainCoinType, address);

            // 构建请求体
            JSONObject existAddressRequest = new JSONObject();
            existAddressRequest.put("address", address);
            existAddressRequest.put("merchantId", MERCHANT_ID);
            existAddressRequest.put("mainCoinType", mainCoinType);
            
            // 发送请求
            UdunResponse response = sendUdunRequest(UDUN_EXIST_URL, existAddressRequest.toJSONString());
            if (response != null && response.isSuccess()) {
                log.info("校验充值地址是否存在完成: 地址存在 success={}", true);
                return response;
            } else {
                log.info("校验充值地址是否存在完成: 地址不存在原因：{}", 
                        response != null ? response.getMessage() : "响应为空");
                return response != null ? response : new UdunResponse(false, "响应为空");
            }
        } catch (Exception e) {
            log.error("校验充值地址是否存在异常: mainCoinType={}, address={}", mainCoinType, address, e);
            return new UdunResponse(false, "校验异常: " + e.getMessage());
        }
    }

    /**
     * 创建用户充值地址
     * @param mainCoinType 主币类型（从mainnet_coin表获取）
     * @return 加密后的用户充值地址
     */
    public String createUserDepositAddress(String mainCoinType) {
        try {
            if (StringUtils.isBlank(UDUN_API_URL)) {
                log.error("Udun创建地址接口未配置");
                return null;
            }

            if (rsaCryptoUtil == null) {
                log.error("RsaCryptoUtil未配置，无法加密地址");
                return null;
            }

            log.info("开始创建用户充值地址: mainCoinType={}", mainCoinType);

            // 构建请求参数
            UdunRequest request = buildUdunRequest(mainCoinType);

            // 发送请求
            UdunResponse response = sendUdunRequest(UDUN_API_URL, request.getBody());
            if (response != null && response.isSuccess()) {
                String originalAddress = response.getAddress();
                if (StringUtils.isBlank(originalAddress)) {
                    log.error("Udun返回的地址为空: mainCoinType={}", mainCoinType);
                    return null;
                }
                
                // 对地址进行加密
                String encryptedAddress = rsaCryptoUtil.encrypt(originalAddress);
                log.info("地址加密成功: mainCoinType={}, 原始地址长度={}, 加密地址长度={}", 
                       mainCoinType, originalAddress.length(), encryptedAddress.length());
                return encryptedAddress;
            } else {
                String errorMsg = response != null ? response.getMessage() : "响应为空";
                log.error("创建用户充值地址失败: mainCoinType={}, error={}", mainCoinType, errorMsg);
                throw new Exception(errorMsg);
            }
        } catch (Exception e) {
            log.error("创建用户充值地址异常: mainCoinType={}", mainCoinType, e);
            return null;
        }
    }

    /**
     * 构建Udun请求参数
     * @param mainCoinType 主币类型（从mainnet_coin表获取）
     */
    private UdunRequest buildUdunRequest(String mainCoinType) {
        String timestamp = String.valueOf(System.currentTimeMillis());
        String nonce = UUID.randomUUID().toString().replace("-", "");

        // 构建请求体
        JSONArray bodyArray = new JSONArray();
        JSONObject addressRequest = new JSONObject();
        addressRequest.put("merchantId", MERCHANT_ID);
        addressRequest.put("mainCoinType", mainCoinType);
        addressRequest.put("callUrl", CALLBACK_URL);
        bodyArray.add(addressRequest);

        String body = bodyArray.toJSONString();

        // 生成签名
        String signString = body + API_KEY + nonce + timestamp;
        String sign = DigestUtils.md5Hex(signString).toLowerCase();

        return new UdunRequest(timestamp, nonce, sign, body);
    }

    /**
     * 验证Udun回调签名
     * @param body 回调请求体
     * @param nonce 随机数
     * @param timestamp 时间戳
     * @param sign 签名
     * @return 验签是否成功
     */
    public boolean verifySign(String body, String nonce, String timestamp, String sign) {
        try {
            // 生成签名字符串：body + API_KEY + nonce + timestamp
            String signString = body + API_KEY + nonce + timestamp;
            // MD5加密并转小写
            String calculatedSign = DigestUtils.md5Hex(signString).toLowerCase();
            
            // 比较签名
            boolean isValid = calculatedSign.equals(sign);
            
            if (isValid) {
                log.info("Udun回调验签成功: timestamp={}, nonce={}", timestamp, nonce);
            } else {
                log.error("Udun回调验签失败: timestamp={}, nonce={}, 计算签名={}, 传入签名={}", 
                       timestamp, nonce, calculatedSign, sign);
            }
            
            return isValid;
        } catch (Exception e) {
            log.error("Udun回调验签异常", e);
            return false;
        }
    }

    /**
     * 通用的Udun API请求方法
     * @param url API地址
     * @param body 请求体JSON字符串
     * @return Udun响应
     */
    private UdunResponse sendUdunRequest(String url, String body) {
        if (restTemplate == null) {
            restTemplate = new RestTemplate();
        }

        try {
            // 生成时间戳和随机数
            String timestamp = String.valueOf(System.currentTimeMillis());
            String nonce = UUID.randomUUID().toString().replace("-", "");
            
            // 生成签名
            String signString = body + API_KEY + nonce + timestamp;
            String sign = DigestUtils.md5Hex(signString).toLowerCase();

            // 构建JSON请求体
            JSONObject requestBody = new JSONObject();
            requestBody.put("timestamp", timestamp);
            requestBody.put("nonce", nonce);
            requestBody.put("sign", sign);
            requestBody.put("body", body);

            // 设置请求头
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.set("Accept", "application/json");

            // 创建请求实体
            HttpEntity<String> requestEntity = new HttpEntity<>(requestBody.toJSONString(), headers);

            // 执行请求
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, requestEntity, String.class);
            
            String responseBody = response.getBody();
            log.info("Udun API响应: url={}, status={}, response={}", url, response.getStatusCode(), responseBody);
            
            // 解析响应
            return parseResponse(responseBody, url);
        } catch (Exception e) {
            log.error("发送Udun API请求失败: url={}", url, e);
            return new UdunResponse(false, "请求失败: " + e.getMessage());
        }
    }

    /**
     * 解析Udun API响应
     */
    private UdunResponse parseResponse(String responseBody, String url) {
        try {
            if (StringUtils.isBlank(responseBody)) {
                return new UdunResponse(false, "响应体为空");
            }

            JSONObject responseJson = JSON.parseObject(responseBody);
            int code = responseJson.getIntValue("code");
            String message = responseJson.getString("message");
            
            if (UDUN_API_URL.equals(url)) {
                if (code == Constant.UDUN_SUCCESS_CODE) {
                    JSONObject data = responseJson.getJSONObject("data");
                    if (data != null) {
                        String address = data.getString("address");
                        String privateKey = data.getString("privateKey");
                        return new UdunResponse(true, message, address, privateKey);
                    } else {
                        return new UdunResponse(false, "响应数据为空");
                    }
                } else {
                    return new UdunResponse(false, message);
                }
            }
            
            // 通用仅返回code,message
            if (code == Constant.UDUN_SUCCESS_CODE) {
                return new UdunResponse(true, message, "", "");
            }
            return new UdunResponse(false, "code=(" + code + ")message=(" + message + ")");
        } catch (Exception e) {
            log.error("解析Udun API响应失败: {}", e.getMessage(), e);
            return new UdunResponse(false, "解析响应失败: " + e.getMessage());
        }
    }

    /**
     * Udun请求参数类
     */
    private static class UdunRequest {
        private String timestamp;
        private String nonce;
        private String sign;
        private String body;

        public UdunRequest(String timestamp, String nonce, String sign, String body) {
            this.timestamp = timestamp;
            this.nonce = nonce;
            this.sign = sign;
            this.body = body;
        }

        public String getTimestamp() { return timestamp; }
        public String getNonce() { return nonce; }
        public String getSign() { return sign; }
        public String getBody() { return body; }
    }

    /**
     * Udun响应类
     */
    public static class UdunResponse {
        private boolean success;
        private String message;
        private String address;
        private String privateKey;

        public UdunResponse(boolean success, String message) {
            this.success = success;
            this.message = message;
        }

        public UdunResponse(boolean success, String message, String address, String privateKey) {
            this.success = success;
            this.message = message;
            this.address = address;
            this.privateKey = privateKey;
        }

        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }
        public String getAddress() { return address; }
        public String getPrivateKey() { return privateKey; }
    }
}
