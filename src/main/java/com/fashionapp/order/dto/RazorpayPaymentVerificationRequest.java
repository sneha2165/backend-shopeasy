package com.fashionapp.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
public class RazorpayPaymentVerificationRequest {

    @NotBlank(message = "Razorpay order ID is required.")
    @Size(max = 100, message = "Razorpay order ID is invalid.")
    private String razorpayOrderId;

    @NotBlank(message = "Razorpay payment ID is required.")
    @Size(max = 100, message = "Razorpay payment ID is invalid.")
    private String razorpayPaymentId;

    @NotBlank(message = "Razorpay payment signature is required.")
    @Size(max = 128, message = "Razorpay payment signature is invalid.")
    private String razorpaySignature;
}
