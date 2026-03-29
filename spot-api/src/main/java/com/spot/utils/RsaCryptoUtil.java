package com.spot.utils;

import com.spot.config.RsaKeyConfig;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;

/**
 * RSA密钥对加解密工具类
 * 使用RSA非对称加密算法
 */
@Slf4j
@Component
public class RsaCryptoUtil {

    // RSA加密算法
    private static final String ALGORITHM = "RSA";
    // 加密模式
    private static final String TRANSFORMATION = "RSA/ECB/PKCS1Padding";
    
    @Value("${rsa.privateKey:}")
    private String privateKey;

    @Value("${rsa.publicKey:}")
    private String publicKey;

    @Autowired(required = false)
    private RsaKeyConfig rsaKeyConfig;

    /**
     * 使用公钥加密
     * @param plainText 明文
     * @param publicKeyStr 公钥字符串
     * @return 加密后的Base64编码字符串
     * @throws Exception 加密异常
     */
    public static String encrypt(String plainText, String publicKeyStr) throws Exception {
        if (plainText == null || plainText.isEmpty()) {
            throw new IllegalArgumentException("明文不能为空");
        }
        if (publicKeyStr == null || publicKeyStr.isEmpty()) {
            throw new IllegalArgumentException("公钥不能为空");
        }

        try {
            // 获取公钥
            PublicKey publicKey = getPublicKey(publicKeyStr);
            
            // 创建密码器
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.ENCRYPT_MODE, publicKey);
            
            // 加密
            byte[] encrypted = cipher.doFinal(plainText.getBytes(StandardCharsets.UTF_8));
            
            // Base64编码
            String result = Base64.encodeBase64String(encrypted);
            
            return result;
        } catch (Exception e) {
            log.error("RSA加密失败: plainText={}", plainText, e);
            throw new Exception("RSA加密失败: " + e.getMessage(), e);
        }
    }

    /**
     * 使用私钥解密
     * @param cipherText Base64编码的密文
     * @param privateKeyStr 私钥字符串
     * @return 解密后的明文
     * @throws Exception 解密异常
     */
    public static String decrypt(String cipherText, String privateKeyStr) throws Exception {
        if (cipherText == null || cipherText.isEmpty()) {
            throw new IllegalArgumentException("密文不能为空");
        }
        if (privateKeyStr == null || privateKeyStr.isEmpty()) {
            throw new IllegalArgumentException("私钥不能为空");
        }

        try {
            // 获取私钥
            PrivateKey privateKey = getPrivateKey(privateKeyStr);
            
            // 创建密码器
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, privateKey);
            
            // Base64解码
            byte[] encrypted = Base64.decodeBase64(cipherText);
            
            // 解密
            byte[] decrypted = cipher.doFinal(encrypted);
            
            String result = new String(decrypted, StandardCharsets.UTF_8);
            
            return result;
        } catch (Exception e) {
            log.error("RSA解密失败: cipherText={}", cipherText, e);
            throw new Exception("RSA解密失败: " + e.getMessage(), e);
        }
    }

    /**
     * 使用配置的公钥加密
     * @param plainText 明文
     * @return 加密后的Base64编码字符串
     * @throws Exception 加密异常
     */
    public String encrypt(String plainText) throws Exception {
        String publicKeyStr = getPublicKey();
        return encrypt(plainText, publicKeyStr);
    }

    /**
     * 使用配置的私钥解密
     * @param cipherText Base64编码的密文
     * @return 解密后的明文
     * @throws Exception 解密异常
     */
    public String decrypt(String cipherText) throws Exception {
        String privateKeyStr = getPrivateKey();
        return decrypt(cipherText, privateKeyStr);
    }

    /**
     * 获取公钥
     * @return 公钥字符串
     */
    public String getPublicKey() {
        if (StringUtils.isNotBlank(publicKey)) {
            return publicKey;
        }
        if (rsaKeyConfig != null && StringUtils.isNotBlank(rsaKeyConfig.getPublicKey())) {
            return rsaKeyConfig.getPublicKey();
        }
        throw new IllegalStateException("公钥未配置，请在配置文件中设置 rsa.publicKey 参数");
    }

    /**
     * 获取私钥
     * @return 私钥字符串
     */
    public String getPrivateKey() {
        if (StringUtils.isNotBlank(privateKey)) {
            return privateKey;
        }
        if (rsaKeyConfig != null && StringUtils.isNotBlank(rsaKeyConfig.getPrivateKey())) {
            return rsaKeyConfig.getPrivateKey();
        }
        throw new IllegalStateException("私钥未配置，请在配置文件中设置 rsa.privateKey 参数");
    }

    /**
     * 获取公钥对象
     * @param publicKeyStr 公钥字符串
     * @return 公钥对象
     * @throws Exception 获取异常
     */
    private static PublicKey getPublicKey(String publicKeyStr) throws Exception {
        try {
            byte[] keyBytes = Base64.decodeBase64(publicKeyStr);
            X509EncodedKeySpec keySpec = new X509EncodedKeySpec(keyBytes);
            KeyFactory keyFactory = KeyFactory.getInstance(ALGORITHM);
            return keyFactory.generatePublic(keySpec);
        } catch (Exception e) {
            log.error("获取公钥失败", e);
            throw new Exception("获取公钥失败: " + e.getMessage(), e);
        }
    }

    /**
     * 获取私钥对象
     * @param privateKeyStr 私钥字符串
     * @return 私钥对象
     * @throws Exception 获取异常
     */
    private static PrivateKey getPrivateKey(String privateKeyStr) throws Exception {
        try {
            byte[] keyBytes = Base64.decodeBase64(privateKeyStr);
            PKCS8EncodedKeySpec keySpec = new PKCS8EncodedKeySpec(keyBytes);
            KeyFactory keyFactory = KeyFactory.getInstance(ALGORITHM);
            return keyFactory.generatePrivate(keySpec);
        } catch (Exception e) {
            log.error("获取私钥失败", e);
            throw new Exception("获取私钥失败: " + e.getMessage(), e);
        }
    }
}
