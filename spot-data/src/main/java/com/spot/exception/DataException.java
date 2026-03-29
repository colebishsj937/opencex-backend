package com.spot.exception;

/**
 * Data业务异常
 * 
 * @author system
 * @date 2026-01-20
 */
public class DataException extends RuntimeException {

    private Integer code;

    public DataException(String message) {
        super(message);
    }

    public DataException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public Integer getCode() {
        return code;
    }

    public void setCode(Integer code) {
        this.code = code;
    }
}

