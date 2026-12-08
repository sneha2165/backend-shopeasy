package com.fashionapp.order.controller;

import com.fashionapp.common.ApiResponse;
import com.fashionapp.order.dto.AdminOrderStatusRequest;
import com.fashionapp.order.dto.OrderResponse;
import com.fashionapp.order.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/orders")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Orders", description = "ADMIN-only order fulfillment")
public class AdminOrderController {

    private final OrderService orderService;

    @GetMapping
    @Operation(summary = "List orders and delivery details needed for fulfillment")
    public ResponseEntity<ApiResponse<List<OrderResponse>>> getOrders() {
        return ResponseEntity.ok(ApiResponse.success("Orders retrieved", orderService.getAllOrdersForAdmin()));
    }

    @PatchMapping("/{orderId}/status")
    @Operation(summary = "Advance or cancel an order using supported status transitions")
    public ResponseEntity<ApiResponse<OrderResponse>> updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody AdminOrderStatusRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Order status updated",
                orderService.updateOrderStatusForAdmin(orderId, request.getStatus())
        ));
    }
}
