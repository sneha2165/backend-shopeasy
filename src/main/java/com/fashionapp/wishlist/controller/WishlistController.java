package com.fashionapp.wishlist.controller;

import com.fashionapp.common.ApiResponse;
import com.fashionapp.common.ResourceNotFoundException;
import com.fashionapp.product.repository.ProductRepository;
import com.fashionapp.security.UserPrincipal;
import com.fashionapp.wishlist.entity.WishlistItem;
import com.fashionapp.wishlist.repository.WishlistRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/wishlist")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Wishlist", description = "Customer wishlist management")
public class WishlistController {

    private final WishlistRepository wishlistRepository;
    private final ProductRepository productRepository;

    @GetMapping
    @Transactional(readOnly = true)
    @Operation(summary = "List product IDs saved in the customer's wishlist")
    public ResponseEntity<ApiResponse<List<Long>>> getWishlist(@AuthenticationPrincipal UserPrincipal customer) {
        List<Long> productIds = wishlistRepository.findAllByUserIdOrderByCreatedAtDesc(customer.getId()).stream()
                .map(WishlistItem::getProductId)
                .toList();
        return ResponseEntity.ok(ApiResponse.success("Wishlist retrieved", productIds));
    }

    @PostMapping("/{productId}")
    @Transactional
    @Operation(summary = "Add a product to the customer's wishlist")
    public ResponseEntity<ApiResponse<List<Long>>> addToWishlist(
            @PathVariable Long productId,
            @AuthenticationPrincipal UserPrincipal customer) {
        if (!productRepository.existsById(productId)) {
            throw new ResourceNotFoundException("Product", "id", productId);
        }
        if (!wishlistRepository.existsByUserIdAndProductId(customer.getId(), productId)) {
            wishlistRepository.save(WishlistItem.builder()
                    .userId(customer.getId())
                    .productId(productId)
                    .build());
        }
        return getWishlist(customer);
    }

    @DeleteMapping("/{productId}")
    @Transactional
    @Operation(summary = "Remove a product from the customer's wishlist")
    public ResponseEntity<ApiResponse<List<Long>>> removeFromWishlist(
            @PathVariable Long productId,
            @AuthenticationPrincipal UserPrincipal customer) {
        wishlistRepository.deleteByUserIdAndProductId(customer.getId(), productId);
        return getWishlist(customer);
    }
}
