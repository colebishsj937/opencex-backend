package com.spot.req;

import lombok.Data;

/**
 * 请求：订单列表分页查询
 */
@Data
public class OrderListReq {
    private String symbol;
    private String side;
    /**
     * 前端可能传的时间范围开始（毫秒），参数名类似 ctime_begin
     */
    private Long ctimeBegin;
    /**
     * 前端可能传的时间范围结束（毫秒），参数名类似 ctime_end
     */
    private Long ctimeEnd;
    private Integer page = 1;
    private Integer size = 10;
}


