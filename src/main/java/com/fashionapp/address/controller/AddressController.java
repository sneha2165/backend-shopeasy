package com.fashionapp.address.controller;

import com.fashionapp.address.dto.AddressRequest;
import com.fashionapp.address.dto.AddressResponse;
import com.fashionapp.address.service.AddressService;
import com.fashionapp.common.ApiResponse;
import com.fashionapp.security.UserPrincipal;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Addresses", description = "Customer saved delivery address book")
public class AddressController {

    private final AddressService addressService;

    @GetMapping
    @Operation(summary = "List saved addresses for the logged-in customer")
    public ResponseEntity<ApiResponse<List<AddressResponse>>> getAddresses(@AuthenticationPrincipal UserPrincipal customer) {
        return ResponseEntity.ok(ApiResponse.success("Addresses retrieved", addressService.getAddressesForUser(customer.getId())));
    }

    @PostMapping
    @Operation(summary = "Save a new delivery address")
    public ResponseEntity<ApiResponse<AddressResponse>> createAddress(
            @Valid @RequestBody AddressRequest request,
            @AuthenticationPrincipal UserPrincipal customer) {
        AddressResponse created = addressService.createAddress(customer.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(HttpStatus.CREATED.value(), "Address saved successfully", created));
    }

    @PutMapping("/{addressId}")
    @Operation(summary = "Update an existing delivery address")
    public ResponseEntity<ApiResponse<AddressResponse>> updateAddress(
            @PathVariable Long addressId,
            @Valid @RequestBody AddressRequest request,
            @AuthenticationPrincipal UserPrincipal customer) {
        return ResponseEntity.ok(ApiResponse.success(
                "Address updated successfully",
                addressService.updateAddress(customer.getId(), addressId, request)
        ));
    }

    @PatchMapping("/{addressId}/default")
    @Operation(summary = "Set a saved address as the default delivery address")
    public ResponseEntity<ApiResponse<AddressResponse>> setDefaultAddress(
            @PathVariable Long addressId,
            @AuthenticationPrincipal UserPrincipal customer) {
        return ResponseEntity.ok(ApiResponse.success(
                "Default delivery address updated",
                addressService.setDefaultAddress(customer.getId(), addressId)
        ));
    }

    @DeleteMapping("/{addressId}")
    @Operation(summary = "Delete a saved delivery address")
    public ResponseEntity<ApiResponse<Void>> deleteAddress(
            @PathVariable Long addressId,
            @AuthenticationPrincipal UserPrincipal customer) {
        addressService.deleteAddress(customer.getId(), addressId);
        return ResponseEntity.ok(ApiResponse.success("Address deleted successfully", null));
    }
}
