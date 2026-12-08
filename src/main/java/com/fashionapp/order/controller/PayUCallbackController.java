package com.fashionapp.order.controller;

import com.fashionapp.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Map;

@RestController
@RequestMapping("/api/payments/payu")
@RequiredArgsConstructor
@Tag(name = "Payments", description = "PayU redirect callback handler")
public class PayUCallbackController {

    private final OrderService orderService;

    @Value("${app.frontend.url:http://localhost:5173}")
    private String frontendUrl;

    @PostMapping(value = "/callback", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE)
    @Operation(summary = "Handle PayU surl/furl form POST callback, verify hash/API, and redirect back to checkout")
    public ResponseEntity<Void> handlePayUCallback(@RequestParam Map<String, String> params) {
        OrderService.PayUCallbackResult result = orderService.handlePayUCallback(params);

        UriComponentsBuilder redirectBuilder = UriComponentsBuilder
                .fromHttpUrl(frontendUrl.trim().replaceAll("/+$", ""))
                .path("/user/checkout")
                .queryParam("payuStatus", result.success() ? "success" : "failed");

        if (result.orderId() != null) {
            redirectBuilder.queryParam("payuOrderId", result.orderId());
        }

        URI redirectUri = redirectBuilder.build().toUri();
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, redirectUri.toString())
                .build();
    }
}
