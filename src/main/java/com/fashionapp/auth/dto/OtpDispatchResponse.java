package com.fashionapp.auth.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OtpDispatchResponse {

    private String maskedEmail;
    private long expiresInMinutes;
    private boolean mailConfigured;
}
