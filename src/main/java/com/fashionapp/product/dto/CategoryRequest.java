package com.fashionapp.product.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryRequest {

    @NotBlank(message = "Category name is required.")
    @Size(max = 100, message = "Category name must be 100 characters or less.")
    private String name;

    @Size(max = 1000, message = "Description must be 1000 characters or less.")
    private String description;

    @Size(max = 500, message = "Image URL must be 500 characters or less.")
    @Pattern(regexp = "^$|^https?://\\S+$", message = "Enter a valid image URL starting with http:// or https://.")
    private String imageUrl;
}
