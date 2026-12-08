package com.fashionapp.product.controller;

import com.fashionapp.common.ApiResponse;
import com.fashionapp.product.dto.ProductResponse;
import com.fashionapp.product.service.ProductService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Products", description = "Customer product catalog")
public class CustomerProductController {

    private final ProductService productService;

    @GetMapping
    @Operation(summary = "List active products")
    public ResponseEntity<ApiResponse<List<ProductResponse>>> getProducts() {
        return ResponseEntity.ok(ApiResponse.success("Products retrieved", productService.getActiveProducts()));
    }
}
