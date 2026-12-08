package com.fashionapp.order.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RazorpayOrderResponse {

    private Long shopEasyOrderId;
    private String orderNumber;
    private String razorpayOrderId;
    private String keyId;
    private Long amount;
    private String currency;
    private String name;
    private String description;
    private String prefillName;
    private String prefillEmail;
    private String prefillContact;
}
