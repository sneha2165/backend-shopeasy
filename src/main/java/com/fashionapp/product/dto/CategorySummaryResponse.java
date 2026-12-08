package com.fashionapp.product.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class CategorySummaryResponse {

    private Long id;
    private String name;
    private String description;
    private String imageUrl;
    private long productCount;
    private long activeProductCount;
    private long totalStock;
}
