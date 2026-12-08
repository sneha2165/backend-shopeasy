package com.fashionapp.product.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class ProductRequest {

    @NotBlank
    @Size(max = 200)
    private String title;

    @NotBlank
    @Size(max = 2000)
    private String description;

    @NotNull
    @DecimalMin("0.01")
    @Digits(integer = 8, fraction = 2)
    private BigDecimal price;

    @NotNull
    @Min(0)
    @Max(100)
    private Integer discountPercent;

    @NotNull
    @Min(0)
    private Integer stockQuantity;

    @NotBlank
    @Size(max = 500)
    @Pattern(regexp = "^https?://\\S+$", message = "Enter a valid product image URL.")
    private String imageUrl;

    @NotBlank
    @Size(max = 100)
    private String brand;

    @NotNull
    @DecimalMin("0.0")
    @DecimalMax("5.0")
    @Digits(integer = 1, fraction = 1)
    private BigDecimal rating;

    @NotBlank
    @Size(max = 100)
    private String category;
}
