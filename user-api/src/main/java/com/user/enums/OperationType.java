package com.user.enums;

/**
 * 操作类型枚举
 */
public enum OperationType {
    RegistByEmail("1", "邮箱注册"),
    BindEmail("2", "绑定邮箱"),
    FindPassword("3", "找回密码"),
    EmailLogin("4", "邮箱登录"),
    LoginAgain("9", "二次登录"),
    AddCryptoAddr("13", "添加提现地址"),
    ModifyEmail("15", "修改邮箱"),
    LoginReminding("16", "登录提醒"),
    CryptoWithdraw("17", "数字货币提现"),
    NewCoinPurchase("21", "IEO新币申购"),
    UnusualLoginReminding("18", "异常登录"),
    InnerWithdraw("19", "内部转账/站内直转"),
    AuthUnBind("20", "關聯帳戶解綁"),
    DeleteAccountByEmail("30", "注销账号"),
    C2C_MARGIN("40", "商家保证金"),
    C2C_CONFIRM("41", "确认打币"),
    scanQRCodeLogin("210", "扫码登录-邮件"),
    UPDATE_PASSWORD("211", "修改密码"),
    GOOGLE_CLOSE("212", "关闭谷歌"),
    CLOSE_PHONE_VALID("213", "关闭手机验证"),
    GOOGLE_BIND("214", "绑定谷歌验证器");

    private final String value;
    private final String desc;

    OperationType(String value, String desc) {
        this.value = value;
        this.desc = desc;
    }

    public String getValue() {
        return value;
    }

    public String getDesc() {
        return desc;
    }

    /**
     * 根据值获取枚举
     */
    public static OperationType getByValue(String value) {
        if (value == null) {
            return null;
        }
        for (OperationType type : OperationType.values()) {
            if (type.value.equals(value)) {
                return type;
            }
        }
        return null;
    }
}

