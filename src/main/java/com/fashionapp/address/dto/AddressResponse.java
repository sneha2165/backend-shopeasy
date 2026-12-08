package com.fashionapp.address.dto;

import com.fashionapp.address.entity.AddressType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AddressResponse {

    private Long id;
    private String fullName;
    private String phoneNumber;
    private String pinCode;
    private String houseNumber;
    private String streetArea;
    private String landmark;
    private String city;
    private String district;
    private String state;
    private AddressType addressType;
    private boolean isDefault;
    private Double latitude;
    private Double longitude;
    private LocalDateTime updatedAt;
}
