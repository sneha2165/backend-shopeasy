package com.fashionapp.review.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ReviewRequest {

    @NotNull(message = "Rating is required.")
    @Min(value = 1, message = "Rating must be between 1 and 5.")
    @Max(value = 5, message = "Rating must be between 1 and 5.")
    private Integer rating;

    @Size(max = 120, message = "Review title must be 120 characters or fewer.")
    private String title;

    @NotBlank(message = "Please enter your review comment.")
    @Size(max = 1000, message = "Review comment must be 1000 characters or fewer.")
    private String comment;
}
