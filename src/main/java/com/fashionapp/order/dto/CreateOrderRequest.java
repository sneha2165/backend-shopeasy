package com.fashionapp.order.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
public class CreateOrderRequest {

    @NotEmpty(message = "An order must contain at least one item.")
    @Size(max = 50, message = "An order cannot contain more than 50 items.")
    @Valid
    private List<OrderItemRequest> items;

    @NotNull(message = "Order total is required.")
    @DecimalMin(value = "0.01", message = "Order total must be greater than zero.")
    @Digits(integer = 10, fraction = 2, message = "Order total must have at most two decimal places.")
    private BigDecimal total;

    @DecimalMin(value = "0.00", message = "Delivery charge cannot be negative.")
    @Digits(integer = 6, fraction = 2, message = "Delivery charge must have at most two decimal places.")
    private BigDecimal deliveryCharge;

    @NotNull(message = "Delivery address is required.")
    @Valid
    private DeliveryAddressRequest deliveryAddress;

    @NotNull(message = "Payment method is required.")
    @Pattern(regexp = "COD|RAZORPAY_TEST|PAYU_TEST", message = "Select Cash on Delivery, Razorpay Test Mode, or PayU Test Mode.")
    private String paymentMethod;
}
