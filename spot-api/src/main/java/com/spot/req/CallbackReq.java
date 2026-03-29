package com.spot.req;

import lombok.Data;

@Data
public class CallbackReq {
    private String timestamp;
    private String nonce;
    private String body;
    private String sign;
}


