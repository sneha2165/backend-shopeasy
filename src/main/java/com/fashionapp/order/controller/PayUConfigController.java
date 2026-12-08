package com.fashionapp.order.controller;

import com.fashionapp.common.ApiResponse;
import com.fashionapp.order.dto.PayUConfigResponse;
import com.fashionapp.order.service.PayUGateway;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments/payu")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "PayU payment gateway configuration")
public class PayUConfigController {

    private final PayUGateway payUGateway;

    @GetMapping("/config")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Check whether PayU Test Mode is configured")
    public ResponseEntity<ApiResponse<PayUConfigResponse>> getConfig() {
        boolean enabled = payUGateway.isConfigured();
        PayUConfigResponse config = PayUConfigResponse.builder()
                .enabled(enabled)
                .mode(payUGateway.getMode())
                .message(enabled
                        ? "PayU " + payUGateway.getMode() + " Mode is available."
                        : "PayU Test Mode is not configured in .env. Cash on Delivery is still available.")
                .build();
        return ResponseEntity.ok(ApiResponse.success("PayU configuration retrieved", config));
    }
}
