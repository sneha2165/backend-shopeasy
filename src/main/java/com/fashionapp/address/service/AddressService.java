package com.fashionapp.address.service;

import com.fashionapp.address.dto.AddressRequest;
import com.fashionapp.address.dto.AddressResponse;
import com.fashionapp.address.entity.CustomerAddress;
import com.fashionapp.address.repository.AddressRepository;
import com.fashionapp.common.ResourceNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final AddressRepository addressRepository;

    @Transactional(readOnly = true)
    public List<AddressResponse> getAddressesForUser(Long userId) {
        return addressRepository.findAllByUserIdOrderByIsDefaultDescUpdatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional
    public AddressResponse createAddress(Long userId, AddressRequest request) {
        long existingCount = addressRepository.countByUserId(userId);
        boolean shouldBeDefault = existingCount == 0 || request.isDefault();

        if (shouldBeDefault) {
            clearDefaultForUser(userId);
        }

        CustomerAddress address = new CustomerAddress();
        address.setUserId(userId);
        applyRequest(address, request, shouldBeDefault);
        return toResponse(addressRepository.save(address));
    }

    @Transactional
    public AddressResponse updateAddress(Long userId, Long addressId, AddressRequest request) {
        CustomerAddress address = addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", "id", addressId));

        boolean shouldBeDefault = request.isDefault() || address.isDefault();
        if (request.isDefault() && !address.isDefault()) {
            clearDefaultForUser(userId);
        }

        applyRequest(address, request, shouldBeDefault);
        return toResponse(addressRepository.save(address));
    }

    @Transactional
    public AddressResponse setDefaultAddress(Long userId, Long addressId) {
        CustomerAddress target = addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", "id", addressId));

        clearDefaultForUser(userId);
        target.setDefault(true);
        return toResponse(addressRepository.save(target));
    }

    @Transactional
    public void deleteAddress(Long userId, Long addressId) {
        CustomerAddress target = addressRepository.findByIdAndUserId(addressId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Address", "id", addressId));

        boolean wasDefault = target.isDefault();
        addressRepository.delete(target);

        if (wasDefault) {
            List<CustomerAddress> remaining = addressRepository.findAllByUserIdOrderByIsDefaultDescUpdatedAtDesc(userId);
            if (!remaining.isEmpty()) {
                CustomerAddress nextDefault = remaining.get(0);
                nextDefault.setDefault(true);
                addressRepository.save(nextDefault);
            }
        }
    }

    public static String normalizeIndianPhone(String rawPhone) {
        if (rawPhone == null) return "";
        String digits = rawPhone.replaceAll("\\D", "");
        if (digits.length() == 12 && digits.startsWith("91")) {
            digits = digits.substring(2);
        }
        return "+91" + digits;
    }

    private void clearDefaultForUser(Long userId) {
        List<CustomerAddress> existing = addressRepository.findAllByUserIdOrderByIsDefaultDescUpdatedAtDesc(userId);
        for (CustomerAddress addr : existing) {
            if (addr.isDefault()) {
                addr.setDefault(false);
                addressRepository.save(addr);
            }
        }
    }

    private void applyRequest(CustomerAddress address, AddressRequest request, boolean isDefault) {
        address.setFullName(request.getFullName().trim());
        address.setPhoneNumber(normalizeIndianPhone(request.getPhoneNumber()));
        address.setPinCode(request.getPinCode().trim());
        address.setHouseNumber(request.getHouseNumber().trim());
        address.setStreetArea(request.getStreetArea().trim());
        address.setLandmark(request.getLandmark() != null && !request.getLandmark().trim().isEmpty()
                ? request.getLandmark().trim()
                : null);
        address.setCity(request.getCity().trim());
        address.setDistrict(request.getDistrict().trim());
        address.setState(request.getState().trim());
        address.setAddressType(request.getAddressType());
        address.setDefault(isDefault);
        address.setLatitude(request.getLatitude());
        address.setLongitude(request.getLongitude());
    }

    private AddressResponse toResponse(CustomerAddress address) {
        return AddressResponse.builder()
                .id(address.getId())
                .fullName(address.getFullName())
                .phoneNumber(address.getPhoneNumber())
                .pinCode(address.getPinCode())
                .houseNumber(address.getHouseNumber())
                .streetArea(address.getStreetArea())
                .landmark(address.getLandmark())
                .city(address.getCity())
                .district(address.getDistrict())
                .state(address.getState())
                .addressType(address.getAddressType())
                .isDefault(address.isDefault())
                .latitude(address.getLatitude())
                .longitude(address.getLongitude())
                .updatedAt(address.getUpdatedAt())
                .build();
    }
}
