package com.user.enums;

public enum TemplateCodeEnum {

    EMAIL("email", "邮箱"),
    USER_EMAIL("user_email", "邮箱"),
    EXCHANGE_NAME("exchange_name", "交易所名称"),
    CODE("code","验证码"),
    VERIFICATION_CODE("verification_code","验证码"),
    OPERATION_TYPE("operation_type","操作类型"),
    CURRENT_TIME("current_time","操作时间"),
    DEVICE("device","设备名称"),
    LOCATION("location","设备地址"),
    IP("IP","登录IP"),
    REASON("reason","原因"),
    AMOUNT("amount","数量"),
    CURRENCY("currency","币种"),
    OPERATION("operation","白名单地址操作类型"),
    BLOCKCHAIN_ADDRESS("blockchain_address","区块链地址"),
    ;

    private String value;
    private String description;
    
    TemplateCodeEnum(String value, String description) {
        this.value = value;
        this.description = description;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public static TemplateCodeEnum fromValue(String value) {
        for (TemplateCodeEnum t : TemplateCodeEnum.values()) {
            if (t.value.equals(value)) {
                return t;
            }
        }
        return null;
    }
}

