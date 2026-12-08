package com.fashionapp.product.dto;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ProductActiveRequest {

    @NotNull
    private Boolean active;
}
