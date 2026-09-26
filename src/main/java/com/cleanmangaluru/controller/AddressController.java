package com.cleanmangaluru.controller;

import com.cleanmangaluru.dto.AddressRequest;
import com.cleanmangaluru.entity.Address;
import com.cleanmangaluru.service.AddressService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/addresses")
public class AddressController {

    private final AddressService addressService;

    public AddressController(AddressService addressService) {
        this.addressService = addressService;
    }

    @GetMapping
    public List<Address> getAllAddresses(
            Authentication authentication) {

        return addressService.getAddressesForLoggedInUser(
                authentication.getName()
        );
    }

    @GetMapping("/{addressId}")
    public Address getAddressById(
            @PathVariable Long addressId,
            Authentication authentication) {

        return addressService.getAddressByIdForLoggedInUser(
                addressId,
                authentication.getName()
        );
    }

    @PostMapping
    public Address createAddress(
            @Valid @RequestBody AddressRequest request,
            Authentication authentication) {

        return addressService.createAddressForLoggedInUser(
                request,
                authentication.getName()
        );
    }
}