package com.fashionapp.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class AdminOrderStatusRequest {

    @NotBlank
    @Pattern(regexp = "PLACED|SHIPPED|DELIVERED|CANCELLED", message = "Select a supported order status.")
    private String status;
}
