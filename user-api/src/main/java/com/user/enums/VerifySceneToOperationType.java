package com.user.enums;

/**
 * 验证场景类型枚举与获取验证码操作类型枚举对应关系
 */
public enum VerifySceneToOperationType {

    REGISTER_AND_LOGIN("1","email_register_login","邮箱注册/登录"),
    CRYPTO_WITHDRAW("9","crypto_withdraw","数字货币提现"),
    ADD_CRYPTO_ADDR("14","add_crypto_addr","添加提现地址"),
    FIND_PASSWORD("41","find_password","找回密码"),
    ;
    private final String value;
    private final String code;
    private final String desc;

    VerifySceneToOperationType(String value, String code, String desc) {
        this.value = value;
        this.code = code;
        this.desc = desc;
    }

    public String getValue() {
        return value;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 根据value获取枚举
     */
    public static VerifySceneToOperationType getByCode(String value) {
        if (value == null) {
            return null;
        }
        for (VerifySceneToOperationType type : VerifySceneToOperationType.values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        return null;
    }
}

