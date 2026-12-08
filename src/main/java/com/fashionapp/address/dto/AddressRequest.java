package com.fashionapp.address.dto;

import com.fashionapp.address.entity.AddressType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class AddressRequest {

    @NotBlank(message = "Full name is required.")
    @Size(max = 100, message = "Full name must be 100 characters or fewer.")
    private String fullName;

    @NotBlank(message = "Mobile number is required.")
    @Pattern(
            regexp = "^(?:\\+91[ -]?)?[6-9][0-9]{9}$",
            message = "Enter a valid 10-digit Indian mobile number after +91."
    )
    private String phoneNumber;

    @NotBlank(message = "PIN code is required.")
    @Pattern(regexp = "^[1-9][0-9]{5}$", message = "Enter a valid 6-digit Indian PIN code.")
    private String pinCode;

    @NotBlank(message = "House / Flat / Building number is required.")
    @Size(max = 200, message = "House / Flat / Building number must be 200 characters or fewer.")
    private String houseNumber;

    @NotBlank(message = "Street / Area / Locality is required.")
    @Size(max = 150, message = "Street / Area / Locality must be 150 characters or fewer.")
    private String streetArea;

    @Size(max = 150, message = "Landmark must be 150 characters or fewer.")
    private String landmark;

    @NotBlank(message = "City is required.")
    @Size(max = 100, message = "City must be 100 characters or fewer.")
    private String city;

    @NotBlank(message = "District is required.")
    @Size(max = 100, message = "District must be 100 characters or fewer.")
    private String district;

    @NotBlank(message = "State is required.")
    @Size(max = 100, message = "State must be 100 characters or fewer.")
    private String state;

    @NotNull(message = "Address type is required.")
    private AddressType addressType;

    private boolean isDefault;

    @DecimalMin(value = "-90.0", message = "Invalid latitude.")
    @DecimalMax(value = "90.0", message = "Invalid latitude.")
    private Double latitude;

    @DecimalMin(value = "-180.0", message = "Invalid longitude.")
    @DecimalMax(value = "180.0", message = "Invalid longitude.")
    private Double longitude;
}
