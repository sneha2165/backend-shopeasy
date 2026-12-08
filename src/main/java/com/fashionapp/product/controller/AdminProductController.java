package com.fashionapp.product.controller;

import com.fashionapp.common.ApiResponse;
import com.fashionapp.product.dto.ProductActiveRequest;
import com.fashionapp.product.dto.ProductRequest;
import com.fashionapp.product.dto.ProductResponse;
import com.fashionapp.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/products")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Products", description = "ADMIN-only product catalog management")
public class AdminProductController {

    private final ProductService productService;

    @GetMapping
    @Operation(summary = "List products, including deactivated products")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getProducts() {
        return ResponseEntity.ok(ApiResponse.success("Products retrieved", productService.getAllProducts()));
    }

    @GetMapping("/categories")
    @Operation(summary = "List product categories")
    public ResponseEntity<ApiResponse<List<String>>> getCategories() {
        return ResponseEntity.ok(ApiResponse.success("Categories retrieved", productService.getCategories()));
    }

    @PostMapping
    @Operation(summary = "Add a product")
    public ResponseEntity<ApiResponse<ProductResponse>> createProduct(@Valid @RequestBody ProductRequest request) {
        ProductResponse product = productService.createProduct(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED.value(), "Product created", product));
    }

    @PutMapping("/{productId}")
    @Operation(summary = "Update a product")
    public ResponseEntity<ApiResponse<ProductResponse>> updateProduct(
            @PathVariable Long productId,
            @Valid @RequestBody ProductRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Product updated", productService.updateProduct(productId, request)));
    }

    @PatchMapping("/{productId}/active")
    @Operation(summary = "Activate or deactivate a product")
    public ResponseEntity<ApiResponse<ProductResponse>> setProductActive(
            @PathVariable Long productId,
            @Valid @RequestBody ProductActiveRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
                "Product availability updated",
                productService.setProductActive(productId, request)
        ));
    }

    @DeleteMapping("/{productId}")
    @Operation(summary = "Delete a product from the catalog")
    public ResponseEntity<ApiResponse<Void>> deleteProduct(@PathVariable Long productId) {
        productService.deleteProduct(productId);
        return ResponseEntity.ok(ApiResponse.success("Product deleted", null));
    }
}
