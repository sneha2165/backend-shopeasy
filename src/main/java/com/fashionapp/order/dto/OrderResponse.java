package com.fashionapp.order.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class OrderResponse {

    private Long id;
    private String orderNumber;
    private String orderStatus;
    private String paymentMethod;
    private String paymentStatus;
    private String deliveryOtp;
    private BigDecimal deliveryCharge;
    private BigDecimal total;
    private DeliveryAddressRequest deliveryAddress;
    private List<OrderItemResponse> items;
    private LocalDateTime orderDate;
}
