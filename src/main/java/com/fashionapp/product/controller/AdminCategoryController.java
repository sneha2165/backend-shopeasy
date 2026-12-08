package com.fashionapp.product.controller;

import com.fashionapp.common.ApiResponse;
import com.fashionapp.product.dto.CategoryRequest;
import com.fashionapp.product.dto.CategorySummaryResponse;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/admin/categories")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
@Tag(name = "Admin Categories", description = "ADMIN-only product category management")
public class AdminCategoryController {

    private final ProductService productService;

    @GetMapping
    @Operation(summary = "List categories with product and stock summaries")
    public ResponseEntity<ApiResponse<List<CategorySummaryResponse>>> getCategories() {
        return ResponseEntity.ok(ApiResponse.success("Categories retrieved", productService.getCategorySummaries()));
    }

    @PostMapping
    @Operation(summary = "Create a product category")
    public ResponseEntity<ApiResponse<CategorySummaryResponse>> createCategory(@Valid @RequestBody CategoryRequest request) {
        CategorySummaryResponse created = productService.createCategory(request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED.value(), "Category created", created));
    }

    @PutMapping("/{categoryId}")
    @Operation(summary = "Update a product category")
    public ResponseEntity<ApiResponse<CategorySummaryResponse>> updateCategory(
            @PathVariable Long categoryId,
            @Valid @RequestBody CategoryRequest request) {
        return ResponseEntity.ok(ApiResponse.success("Category updated", productService.updateCategory(categoryId, request)));
    }

    @DeleteMapping("/{categoryId}")
    @Operation(summary = "Delete an empty product category")
    public ResponseEntity<ApiResponse<Void>> deleteCategory(@PathVariable Long categoryId) {
        productService.deleteCategory(categoryId);
        return ResponseEntity.ok(ApiResponse.success("Category deleted", null));
    }
}
