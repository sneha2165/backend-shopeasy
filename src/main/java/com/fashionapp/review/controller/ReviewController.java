package com.fashionapp.review.controller;

import com.fashionapp.common.ApiResponse;
import com.fashionapp.common.ResourceNotFoundException;
import com.fashionapp.product.entity.Product;
import com.fashionapp.product.repository.ProductRepository;
import com.fashionapp.review.dto.ProductReviewsSummaryResponse;
import com.fashionapp.review.dto.ReviewRequest;
import com.fashionapp.review.dto.ReviewResponse;
import com.fashionapp.review.entity.ProductReview;
import com.fashionapp.review.repository.ProductReviewRepository;
import com.fashionapp.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@RestController
@RequestMapping("/api/products/{productId}/reviews")
@RequiredArgsConstructor
@Tag(name = "Product Reviews", description = "Customer ratings and reviews")
public class ReviewController {

    private final ProductReviewRepository reviewRepository;
    private final ProductRepository productRepository;

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List ratings and reviews for a product")
    public ResponseEntity<ApiResponse<ProductReviewsSummaryResponse>> getReviews(@PathVariable Long productId) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));

        List<ProductReview> reviews = reviewRepository.findAllByProductIdOrderByCreatedAtDesc(productId);
        BigDecimal avg = computeAverage(reviews, product.getRating());

        ProductReviewsSummaryResponse payload = ProductReviewsSummaryResponse.builder()
                .averageRating(avg)
                .totalReviews(reviews.size())
                .reviews(reviews.stream().map(this::toResponse).toList())
                .build();
        return ResponseEntity.ok(ApiResponse.success("Reviews retrieved", payload));
    }

    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    @Transactional
    @Operation(summary = "Submit or update a rating and review for a product")
    public ResponseEntity<ApiResponse<ProductReviewsSummaryResponse>> submitReview(
            @PathVariable Long productId,
            @Valid @RequestBody ReviewRequest request,
            @AuthenticationPrincipal UserPrincipal customer) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product", "id", productId));

        ProductReview review = reviewRepository.findByProductIdAndUserId(productId, customer.getId())
                .orElseGet(() -> ProductReview.builder()
                        .productId(productId)
                        .userId(customer.getId())
                        .build());

        review.setReviewerName(customer.getFullName() != null && !customer.getFullName().isBlank()
                ? customer.getFullName()
                : customer.getUsername());
        review.setRating(request.getRating());
        review.setTitle(request.getTitle() != null && !request.getTitle().trim().isEmpty()
                ? request.getTitle().trim()
                : null);
        review.setComment(request.getComment().trim());
        reviewRepository.save(review);

        List<ProductReview> allReviews = reviewRepository.findAllByProductIdOrderByCreatedAtDesc(productId);
        BigDecimal newAvg = computeAverage(allReviews, product.getRating());
        product.setRating(newAvg);
        productRepository.save(product);

        ProductReviewsSummaryResponse payload = ProductReviewsSummaryResponse.builder()
                .averageRating(newAvg)
                .totalReviews(allReviews.size())
                .reviews(allReviews.stream().map(this::toResponse).toList())
                .build();
        return ResponseEntity.ok(ApiResponse.success("Review saved successfully", payload));
    }

    private BigDecimal computeAverage(List<ProductReview> reviews, BigDecimal fallback) {
        if (reviews.isEmpty()) {
            return fallback != null ? fallback : BigDecimal.valueOf(4.5);
        }
        double avg = reviews.stream().mapToInt(ProductReview::getRating).average().orElse(4.5);
        return BigDecimal.valueOf(avg).setScale(1, RoundingMode.HALF_UP);
    }

    private ReviewResponse toResponse(ProductReview review) {
        return ReviewResponse.builder()
                .id(review.getId())
                .productId(review.getProductId())
                .userId(review.getUserId())
                .reviewerName(review.getReviewerName())
                .rating(review.getRating())
                .title(review.getTitle())
                .comment(review.getComment())
                .createdAt(review.getCreatedAt())
                .build();
    }
}
