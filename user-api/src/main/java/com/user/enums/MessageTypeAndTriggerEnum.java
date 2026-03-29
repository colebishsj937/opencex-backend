package com.user.enums;

public enum MessageTypeAndTriggerEnum {

    ACCOUNT_SECURITY("2", "账户与安全","1","注册成功欢迎信"),
    LONG_TRADE("2", "账户与安全","2","登录/注册邮箱验证"),
    TWO_FACTOR_AUTHENTICATION("2", "账户与安全","3","二次验证(2FA)启用/关闭/重置"),
    NEW_DEVICE("2", "账户与安全","4","新设备登录尝试/成功"),
    PASSWORD_UPDATE("2", "账户与安全","5","密码修改成功"),
    ACCOUNT_LOCK("2", "账户与安全","6","账户被锁定/冻结"),
    SAFETY_REMINDER("2", "账户与安全","7","安全提示/风险提示"),
    RESET_PASSWORD("2", "账户与安全","41","找回密码/重置密码"),
    DEPOSIT_SUCCESS("3", "资产操作","8","充值/存款成功"),
    WITHDRAW_CODE("3", "资产操作","9","提币验证码"),
    WITHDRAW_REQUEST("3", "资产操作","10","提现/取款请求提交"),
    WITHDRAW_CHECK_SUC("3", "资产操作","11","提现/取款审核通过，已发送"),
    WITHDRAW_CHECK_FAIT("3", "资产操作","12","提现/取款被拒绝/失败"),
    WITHDRAW_SUCCESS("3", "资产操作","13","提现/取款成功到账(链上确认)"),
    WITHDRAW_ADDRESS_WHITELIST("3", "资产操作","14","添加现/修改提地址白名单验证"),
    INSTANT_SWAP_SUCCESS("3", "资产操作","15","闪兑成功"),
    INSTANT_SWAP_FAIT("3", "资产操作","16","闪兑失败(如价格滑点)"),
    ;

    private String typeValue;
    private String typeDescription;
    private String triggerValue;
    private String triggerDescription;

    MessageTypeAndTriggerEnum(String typeValue, String typeDescription, String triggerValue, String triggerDescription) {
        this.typeValue = typeValue;
        this.typeDescription = typeDescription;
        this.triggerValue = triggerValue;
        this.triggerDescription = triggerDescription;
    }

    public String getTypeValue() {
        return typeValue;
    }

    public void setTypeValue(String typeValue) {
        this.typeValue = typeValue;
    }

    public String getTypeDescription() {
        return typeDescription;
    }

    public void setTypeDescription(String typeDescription) {
        this.typeDescription = typeDescription;
    }

    public String getTriggerValue() {
        return triggerValue;
    }

    public void setTriggerValue(String triggerValue) {
        this.triggerValue = triggerValue;
    }

    public String getTriggerDescription() {
        return triggerDescription;
    }

    public void setTriggerDescription(String triggerDescription) {
        this.triggerDescription = triggerDescription;
    }

    /**
     * 根据value获取枚举
     */
    public static MessageTypeAndTriggerEnum fromValue(String typeValue, String triggerValue) {
        for (MessageTypeAndTriggerEnum t : MessageTypeAndTriggerEnum.values()) {
            if (t.typeValue.equals(typeValue) && t.triggerValue.equals(triggerValue)) {
                return t;
            }
        }
        return null;
    }
    
    public static MessageTypeAndTriggerEnum getByTrigger(String triggerValue) {
        for (MessageTypeAndTriggerEnum t : MessageTypeAndTriggerEnum.values()) {
            if (t.triggerValue.equals(triggerValue)) {
                return t;
            }
        }
        return null;
    }

    public static String getTypeByTrigger(String triggerValue) {
        for (MessageTypeAndTriggerEnum t : MessageTypeAndTriggerEnum.values()) {
            if (t.triggerValue.equals(triggerValue)) {
                return t.getTypeValue();
            }
        }
        return null;
    }
}

