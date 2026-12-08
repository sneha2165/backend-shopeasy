package com.fashionapp.auth.dto;

import java.math.BigDecimal;

public record AdminDashboardSummary(
        long customerCount,
        long totalProductCount,
        long activeProductCount,
        long lowStockProductCount,
        long totalOrderCount,
        long ordersToFulfillCount,
        long deliveredOrderCount,
        BigDecimal totalSalesAmount,
        BigDecimal paidSalesAmount) {
}
