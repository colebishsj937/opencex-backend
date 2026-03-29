package com.user.util;

import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;
import java.util.Objects;

/**
 * 公共返回结果类
 * @param <T> 返回数据的类型
 */
public class Result<T> implements Serializable {
    /**
     * 响应码
     */
    private String code;
    
    /**
     * 响应消息
     */
    private String msg;
    
    /**
     * 返回数据
     */
    private T data;
    
    /**
     * 消息（备用字段）
     */
    private String message;
    
    /**
     * 是否成功
     */
    private Boolean succ;

    public Result() {
    }

    public Result(String code, String msg, T data, String message, Boolean succ) {
        this.code = code;
        this.msg = msg;
        this.data = data;
        this.message = message;
        this.succ = succ;
    }

    /**
     * 创建成功结果
     */
    public static <T> Result<T> success(T data) {
        return new Result<>("0", "suc", data, null, true);
    }

    /**
     * 创建成功结果（带消息）
     */
    public static <T> Result<T> success(String msg, T data) {
        return new Result<>("0", msg, data, null, true);
    }

    /**
     * 创建失败结果
     */
    public static <T> Result<T> fail(String code, String msg) {
        return new Result<>(code, msg, null, null, false);
    }

    /**
     * 创建失败结果（带数据）
     */
    public static <T> Result<T> fail(String code, String msg, T data) {
        return new Result<>(code, msg, data, null, false);
    }

    public boolean isSuccess() {
        return StringUtils.equalsIgnoreCase("0", this.code) && Objects.nonNull(data);
    }

    public boolean isTradeSuccess() {
        return StringUtils.equalsIgnoreCase("0", this.code);
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = code;
    }

    public String getMsg() {
        return msg;
    }

    public void setMsg(String msg) {
        this.msg = msg;
    }

    public T getData() {
        return data;
    }

    public void setData(T data) {
        this.data = data;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public Boolean getSucc() {
        return succ;
    }

    public void setSucc(Boolean succ) {
        this.succ = succ;
    }
}

