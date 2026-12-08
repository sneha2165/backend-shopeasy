package com.fashionapp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProfileRequest {

    @NotBlank(message = "Full name is required")
    @Size(min = 2, max = 100, message = "Full name must be between 2 and 100 characters")
    private String fullName;

    @Pattern(
            regexp = "^$|^(?:\\+91[ -]?)?[6-9][0-9]{9}$",
            message = "Enter a valid 10-digit Indian mobile number after +91."
    )
    private String phone;
}
