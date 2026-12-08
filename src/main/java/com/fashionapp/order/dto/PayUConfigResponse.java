package com.fashionapp.order.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PayUConfigResponse {

    private boolean enabled;
    private String mode;
    private String message;
}
