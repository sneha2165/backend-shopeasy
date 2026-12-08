package com.fashionapp.order.controller;

import com.fashionapp.common.ApiResponse;
import com.fashionapp.order.dto.CreateOrderRequest;
import com.fashionapp.order.dto.OrderResponse;
import com.fashionapp.order.dto.PayUCheckoutResponse;
import com.fashionapp.order.dto.RazorpayOrderResponse;
import com.fashionapp.order.dto.RazorpayPaymentVerificationRequest;
import com.fashionapp.order.service.OrderService;
import com.fashionapp.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
@Tag(name = "Orders", description = "Authenticated customer order placement")
public class OrderController {

    private final OrderService orderService;

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Place a Cash on Delivery order")
    public ResponseEntity<ApiResponse<OrderResponse>> createOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @AuthenticationPrincipal UserPrincipal customer) {
        OrderResponse order = orderService.createOrder(request, customer);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED.value(), "Order placed successfully", order));
    }

    @GetMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "List all orders placed by the current customer")
    public ResponseEntity<ApiResponse<java.util.List<OrderResponse>>> getMyOrders(
            @AuthenticationPrincipal UserPrincipal customer) {
        return ResponseEntity.ok(ApiResponse.success("Orders retrieved", orderService.getOrdersForCustomer(customer)));
    }

    @GetMapping("/{orderId}")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Fetch a single order placed by the current customer")
    public ResponseEntity<ApiResponse<OrderResponse>> getOrder(
            @PathVariable Long orderId,
            @AuthenticationPrincipal UserPrincipal customer) {
        return ResponseEntity.ok(ApiResponse.success("Order retrieved", orderService.getOrderForCustomer(orderId, customer)));
    }

    @PostMapping("/{orderId}/cancel")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Cancel a placed COD/unpaid order owned by the current customer")
    public ResponseEntity<ApiResponse<OrderResponse>> cancelOrder(
            @PathVariable Long orderId,
            @AuthenticationPrincipal UserPrincipal customer) {
        return ResponseEntity.ok(ApiResponse.success("Order cancelled", orderService.cancelOrderForCustomer(orderId, customer)));
    }

    @PostMapping("/razorpay")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Create a ShopEasy and Razorpay order in Test Mode")
    public ResponseEntity<ApiResponse<RazorpayOrderResponse>> createRazorpayOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @AuthenticationPrincipal UserPrincipal customer) {
        RazorpayOrderResponse order = orderService.createRazorpayOrder(request, customer);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED.value(), "Razorpay Test Mode order created", order));
    }

    @PostMapping("/{orderId}/razorpay/verify")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Verify a Razorpay payment and mark the ShopEasy order as paid")
    public ResponseEntity<ApiResponse<OrderResponse>> verifyRazorpayPayment(
            @PathVariable Long orderId,
            @Valid @RequestBody RazorpayPaymentVerificationRequest request,
            @AuthenticationPrincipal UserPrincipal customer) {
        OrderResponse order = orderService.verifyRazorpayPayment(orderId, request, customer);
        return ResponseEntity.ok(ApiResponse.success(HttpStatus.OK.value(), "Razorpay payment verified", order));
    }

    @PostMapping("/payu")
    @PreAuthorize("hasRole('CUSTOMER')")
    @Operation(summary = "Create a ShopEasy order and signed PayU Hosted Checkout payload")
    public ResponseEntity<ApiResponse<PayUCheckoutResponse>> createPayUOrder(
            @Valid @RequestBody CreateOrderRequest request,
            @AuthenticationPrincipal UserPrincipal customer,
            HttpServletRequest httpRequest) {
        String callbackUrl = ServletUriComponentsBuilder.fromContextPath(httpRequest)
                .path("/api/payments/payu/callback")
                .build()
                .toUriString();

        PayUCheckoutResponse checkout = orderService.createPayUOrder(request, customer, callbackUrl);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED.value(), "PayU checkout initialized", checkout));
    }
}
