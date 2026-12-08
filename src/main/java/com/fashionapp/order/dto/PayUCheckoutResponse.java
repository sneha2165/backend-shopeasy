package com.fashionapp.order.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PayUCheckoutResponse {

    private Long shopEasyOrderId;
    private String orderNumber;
    private String actionUrl;
    private String key;
    private String txnid;
    private String amount;
    private String productinfo;
    private String firstname;
    private String email;
    private String phone;
    private String surl;
    private String furl;
    private String hash;
}
