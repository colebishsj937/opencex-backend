package com.spot.enums;

import lombok.Getter;

/**
 * API响应结果码枚举
 */
@Getter
public enum ApiResultCode {

    /**
     * 成功
     */
    SUCCESS("0", "成功"),

    /**
     * 用户未登录
     */
    USER_NOT_LOGIN("10001", "用户未登录"),

    /**
     * 参数错误
     */
    PARAMETER_ERROR("10002", "参数错误"),

    /**
     * 余额不足
     */
    INSUFFICIENT_BALANCE("10003", "余额不足"),

    /**
     * 内部提现失败
     */
    INTERNAL_WITHDRAW_FAILED("10004", "内部提现失败"),

    /**
     * 提现失败
     */
    WITHDRAW_FAILED("10005", "提现失败"),

    /**
     * 划转失败
     */
    TRANSFER_FAILED("10006", "划转失败"),

    /**
     * 提现地址格式错误
     */
    WITHDRAW_ADDRESS_FORMAT_ERROR("10007", "提现地址格式错误"),

    /**
     * 创建订单失败
     */
    CREATE_ORDER_FAILED("10008", "创建订单失败"),

    /**
     * 撤单失败
     */
    CANCEL_ORDER_FAILED("10009", "撤单失败"),

    /**
     * 查询失败
     */
    QUERY_FAILED("10010", "查询失败"),

    /**
     * 时间格式错误
     */
    TIME_FORMAT_ERROR("10011", "时间格式错误"),

    /**
     * 币种符号不能为空
     */
    COIN_SYMBOL_EMPTY("10012", "币种符号不能为空"),

    /**
     * 未找到该币种的扩展信息
     */
    COIN_SYMBOL_EXT_NOT_FOUND("10013", "未找到该币种的扩展信息"),

    /**
     * 查询币种扩展信息失败
     */
    QUERY_COIN_SYMBOL_EXT_FAILED("10014", "查询币种扩展信息失败"),

    /**
     * 邮箱验证码错误或已过期
     */
    EMAIL_CODE_ERROR("10015", "邮箱验证码错误或已过期"),

    /**
     * 谷歌验证码错误
     */
    GOOGLE_CODE_ERROR("10016", "谷歌验证码错误"),

    /**
     * 未开启谷歌验证
     */
    GOOGLE_NOT_OPENED("10017", "未开启谷歌验证"),

    /**
     * 超出单次最大提现金额
     */
    WITHDRAW_MAX_AMOUNT_EXCEEDED("10018", "超出单次最大提现金额"),

    /**
     * 低于最小提现金额
     */
    WITHDRAW_MIN_AMOUNT_NOT_MET("10019", "低于最小提现金额"),

    /**
     * 超出每日最大提现金额
     */
    WITHDRAW_MAX_DAY_EXCEEDED("10020", "超出每日最大提现金额"),

    /**
     * 未认证用户需要实名认证
     */
    WITHDRAW_REQUIRE_AUTH("10021", "未认证用户需要实名认证");

    /**
     * 错误码
     */
    private final String code;

    /**
     * 错误消息
     */
    private final String message;

    ApiResultCode(String code, String message) {
        this.code = code;
        this.message = message;
    }

    /**
     * 根据错误码获取枚举
     *
     * @param code 错误码
     * @return 枚举对象，如果不存在则返回null
     */
    public static ApiResultCode fromCode(String code) {
        if (code == null) {
            return null;
        }
        for (ApiResultCode resultCode : values()) {
            if (resultCode.getCode().equals(code)) {
                return resultCode;
            }
        }
        return null;
    }
}
