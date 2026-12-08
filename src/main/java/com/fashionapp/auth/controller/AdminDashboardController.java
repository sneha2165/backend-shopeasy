package com.fashionapp.auth.controller;

import com.fashionapp.auth.dto.AdminDashboardSummary;
import com.fashionapp.auth.entity.Role;
import com.fashionapp.auth.repository.UserRepository;
import com.fashionapp.common.ApiResponse;
import com.fashionapp.order.repository.OrderRepository;
import com.fashionapp.product.repository.ProductRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
@Tag(name = "Admin", description = "Protected administrative endpoints")
public class AdminDashboardController {

    private final UserRepository userRepository;
    private final ProductRepository productRepository;
    private final OrderRepository orderRepository;

    @GetMapping("/dashboard")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin dashboard overview data (Requires ADMIN role)")
    public ResponseEntity<ApiResponse<AdminDashboardSummary>> getDashboardStats() {
        BigDecimal totalSales = orderRepository.sumConfirmedSalesAmount();
        BigDecimal paidSales = orderRepository.sumPaidSalesAmount();

        AdminDashboardSummary summary = new AdminDashboardSummary(
                userRepository.countByRole(Role.CUSTOMER),
                productRepository.count(),
                productRepository.countByActiveTrue(),
                productRepository.countByActiveTrueAndStockQuantityLessThanEqual(5),
                orderRepository.count(),
                orderRepository.countByOrderStatusIn(List.of("PLACED", "SHIPPED")),
                orderRepository.countByOrderStatus("DELIVERED"),
                totalSales != null ? totalSales : BigDecimal.ZERO,
                paidSales != null ? paidSales : BigDecimal.ZERO
        );
        return ResponseEntity.ok(ApiResponse.success("Admin dashboard summary retrieved", summary));
    }
}
