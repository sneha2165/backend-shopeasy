package com.fashionapp.product.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class ProductResponse {

    private Long id;
    private String title;
    private String description;
    private BigDecimal price;
    private Integer discountPercent;
    private Integer stockQuantity;
    private String imageUrl;
    private String brand;
    private BigDecimal rating;
    private String category;
    private boolean active;
}
