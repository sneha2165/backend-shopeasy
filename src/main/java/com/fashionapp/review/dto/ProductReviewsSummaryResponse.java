package com.fashionapp.review.dto;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
public class ProductReviewsSummaryResponse {

    private BigDecimal averageRating;
    private int totalReviews;
    private List<ReviewResponse> reviews;
}
