package com.fashionapp.address.service;

import com.fashionapp.address.dto.AddressRequest;
import com.fashionapp.address.entity.AddressType;
import com.fashionapp.address.entity.CustomerAddress;
import com.fashionapp.address.repository.AddressRepository;
import com.fashionapp.common.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AddressServiceTest {

    @Mock
    private AddressRepository addressRepository;

    private AddressService addressService;

    @BeforeEach
    void setUp() {
        addressService = new AddressService(addressRepository);
    }

    @Test
    void normalizesIndianPhoneAndSetsFirstAddressAsDefault() {
        when(addressRepository.countByUserId(5L)).thenReturn(0L);
        when(addressRepository.findAllByUserIdOrderByIsDefaultDescUpdatedAtDesc(5L)).thenReturn(List.of());
        when(addressRepository.save(any(CustomerAddress.class))).thenAnswer(inv -> {
            CustomerAddress saved = inv.getArgument(0);
            saved.setId(1L);
            return saved;
        });

        AddressRequest req = new AddressRequest();
        req.setFullName("Aarav Verma");
        req.setPhoneNumber("9876543210");
        req.setPinCode("560001");
        req.setHouseNumber("Flat 201");
        req.setStreetArea("MG Road");
        req.setLandmark("Near Metro");
        req.setCity("Bengaluru");
        req.setDistrict("Bengaluru Urban");
        req.setState("Karnataka");
        req.setAddressType(AddressType.HOME);
        req.setDefault(false);
        req.setLatitude(12.9716);
        req.setLongitude(77.5946);

        var response = addressService.createAddress(5L, req);

        assertEquals("+919876543210", response.getPhoneNumber());
        assertTrue(response.isDefault());
        assertEquals(AddressType.HOME, response.getAddressType());
        assertEquals(12.9716, response.getLatitude());
    }

    @Test
    void preventsAccessingAnotherUsersAddress() {
        when(addressRepository.findByIdAndUserId(10L, 99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> addressService.setDefaultAddress(99L, 10L));
    }

    @Test
    void promotesNextAddressToDefaultWhenDefaultIsDeleted() {
        CustomerAddress first = CustomerAddress.builder().id(1L).userId(5L).isDefault(true).build();
        CustomerAddress second = CustomerAddress.builder().id(2L).userId(5L).isDefault(false).build();

        when(addressRepository.findByIdAndUserId(1L, 5L)).thenReturn(Optional.of(first));
        when(addressRepository.findAllByUserIdOrderByIsDefaultDescUpdatedAtDesc(5L)).thenReturn(List.of(second));

        addressService.deleteAddress(5L, 1L);

        verify(addressRepository).delete(first);
        assertTrue(second.isDefault());
        verify(addressRepository).save(second);
    }
}
