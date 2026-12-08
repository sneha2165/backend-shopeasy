package com.fashionapp.order.controller;

import com.fashionapp.common.ApiResponse;
import com.fashionapp.order.dto.RazorpayConfigResponse;
import com.fashionapp.order.service.RazorpayGateway;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments/razorpay")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "Razorpay Test Mode configuration")
public class RazorpayConfigController {

    private final RazorpayGateway razorpayGateway;

    @GetMapping("/config")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Check whether Razorpay Test Mode is configured")
    public ResponseEntity<ApiResponse<RazorpayConfigResponse>> getConfig() {
        boolean enabled = razorpayGateway.isTestModeConfigured();
        RazorpayConfigResponse config = RazorpayConfigResponse.builder()
                .enabled(enabled)
                .keyId(razorpayGateway.getTestKeyId())
                .mode("TEST")
                .message(enabled
                        ? "Razorpay Test Mode is available."
                        : "Razorpay Test Mode is not configured. Cash on Delivery is still available.")
                .build();
        return ResponseEntity.ok(ApiResponse.success("Razorpay Test Mode configuration retrieved", config));
    }
}
