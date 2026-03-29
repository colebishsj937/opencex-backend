package com.user.enums;

/**
 * 验证场景类型枚举
 * 用于区分不同的验证场景，生成不同的Redis key
 */
public enum VerifySceneType {

    /**
     * 邮箱注册/登录
     */
    REGISTER_AND_LOGIN("email_register_login", "邮箱注册/登录"),

    /**
     * 找回密码
     */
    FIND_PASSWORD("find_password", "找回密码"),

    /**
     * 修改邮箱
     */
    MODIFY_EMAIL("modify_email", "修改邮箱"),

    /**
     * 数字货币提现
     */
    CRYPTO_WITHDRAW("crypto_withdraw", "数字货币提现"),

    /**
     * 添加提现地址
     */
    ADD_CRYPTO_ADDR("add_crypto_addr", "添加提现地址"),

    /**
     * 修改密码
     */
    UPDATE_PASSWORD("update_password", "修改密码"),

    /**
     * 关闭谷歌验证
     */
    CLOSE_GOOGLE("close_google", "关闭"),

    /**
     * 绑定谷歌验证器
     */
    GOOGLE_BIND("google_bind", "启用"),

    /**
     * 其他操作
     */
    OTHER("other", "其他操作"),
    ;

    private final String code;
    private final String desc;

    VerifySceneType(String code, String desc) {
        this.code = code;
        this.desc = desc;
    }

    public String getCode() {
        return code;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 根据code获取枚举
     */
    public static VerifySceneType getByCode(String code) {
        if (code == null) {
            return null;
        }
        for (VerifySceneType type : VerifySceneType.values()) {
            if (type.code.equals(code)) {
                return type;
            }
        }
        return null;
    }
}

