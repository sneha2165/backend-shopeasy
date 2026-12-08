package com.fashionapp.order.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RazorpayConfigResponse {

    private boolean enabled;
    private String keyId;
    private String mode;
    private String message;
}
