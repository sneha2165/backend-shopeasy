package com.fashionapp.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DeliveryAddressRequest {

    public DeliveryAddressRequest(
            String fullName,
            String phoneNumber,
            String houseAddress,
            String area,
            String city,
            String state,
            String pinCode,
            String deliveryInstructions) {
        this.fullName = fullName;
        this.phoneNumber = phoneNumber;
        this.houseAddress = houseAddress;
        this.area = area;
        this.city = city;
        this.state = state;
        this.pinCode = pinCode;
        this.deliveryInstructions = deliveryInstructions;
    }

    @NotBlank(message = "Enter the recipient's full name.")
    @Size(max = 100, message = "Full name must be 100 characters or fewer.")
    private String fullName;

    @NotBlank(message = "Enter a phone number.")
    @Pattern(regexp = "^(?:\\+91[ -]?)?[6-9][0-9]{9}$",
            message = "Enter a valid 10-digit Indian mobile number, optionally with +91.")
    private String phoneNumber;

    @NotBlank(message = "Enter a house or street address.")
    @Size(max = 200, message = "House or street address must be 200 characters or fewer.")
    private String houseAddress;

    @NotBlank(message = "Enter an area or locality.")
    @Size(max = 150, message = "Area must be 150 characters or fewer.")
    private String area;

    @NotBlank(message = "Enter a city.")
    @Size(max = 100, message = "City must be 100 characters or fewer.")
    private String city;

    @NotBlank(message = "Enter a state.")
    @Size(max = 100, message = "State must be 100 characters or fewer.")
    private String state;

    @NotBlank(message = "Enter a PIN code.")
    @Pattern(regexp = "^[1-9][0-9]{5}$", message = "Enter a valid 6-digit PIN code.")
    private String pinCode;

    @Size(max = 500, message = "Delivery instructions must be 500 characters or fewer.")
    private String deliveryInstructions;

    @Size(max = 150, message = "Landmark must be 150 characters or fewer.")
    private String landmark;

    @Size(max = 100, message = "District must be 100 characters or fewer.")
    private String district;

    @Size(max = 20, message = "Address type must be 20 characters or fewer.")
    private String addressType;

    private Double latitude;

    private Double longitude;
}
