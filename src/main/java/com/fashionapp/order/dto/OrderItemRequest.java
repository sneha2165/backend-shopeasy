package com.fashionapp.order.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
public class OrderItemRequest {

    @NotNull(message = "Product ID is required.")
    @Positive(message = "Product ID must be positive.")
    private Long productId;

    @NotBlank(message = "Product name is required.")
    @Size(max = 200, message = "Product name must be 200 characters or fewer.")
    private String title;

    @NotNull(message = "Unit price is required.")
    @Digits(integer = 8, fraction = 2, message = "Unit price must have at most two decimal places.")
    @Positive(message = "Unit price must be greater than zero.")
    private BigDecimal unitPrice;

    @NotNull(message = "Quantity is required.")
    @Min(value = 1, message = "Quantity must be at least one.")
    private Integer quantity;
}
