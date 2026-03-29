package com.spot.req;

import lombok.Data;

/**
 * 请求：资金流水列表查询
 */
@Data
public class AccountRecordListReq {
    private String symbol;
    private Integer type;
    private String source;
    /**
     * 前端传时间戳（秒），例如 1700000000
     */
    private Long startTime;
    /**
     * 前端传时间戳（秒），例如 1700003600
     */
    private Long endTime;
    /**
     * 兼容旧接口：前端可能直接传毫秒级时间范围参数 ctime_begin
     */
    private Long ctimeBegin;
    /**
     * 兼容旧接口：前端可能直接传毫秒级时间范围参数 ctime_end
     */
    private Long ctimeEnd;
    private Integer page = 1;
    private Integer size = 10;
}


