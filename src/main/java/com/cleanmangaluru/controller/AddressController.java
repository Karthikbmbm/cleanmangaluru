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

    // ============================================================
    // GET ALL ADDRESSES
    // ============================================================

    @GetMapping
    public List<Address> getAllAddresses(
            Authentication authentication) {

        return addressService.getAddressesForLoggedInUser(
                authentication.getName()
        );
    }

    // ============================================================
    // GET ADDRESS BY ID
    // ============================================================

    @GetMapping("/{addressId}")
    public Address getAddressById(
            @PathVariable Long addressId,
            Authentication authentication) {

        return addressService.getAddressByIdForLoggedInUser(
                addressId,
                authentication.getName()
        );
    }

    // ============================================================
    // GET ADDRESS FOR BOOKING
    // ============================================================

    @GetMapping("/booking/{bookingId}")
    public Address getAddressForBooking(
            @PathVariable Long bookingId,
            Authentication authentication) {

        return addressService.getAddressForBookingForLoggedInUser(
                bookingId,
                authentication.getName()
        );
    }

    // ============================================================
    // CREATE ADDRESS
    // ============================================================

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