package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.AddressRequest;
import com.cleanmangaluru.entity.Address;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.exception.ResourceNotFoundException;
import com.cleanmangaluru.repository.AddressRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;

    public AddressService(
            AddressRepository addressRepository,
            UserRepository userRepository) {

        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
    }

    // ============================================================
    // EXISTING METHODS
    // ============================================================

    public List<Address> getAllAddresses() {

        return addressRepository.findAll();
    }

    public java.util.Optional<Address> getAddressById(Long addressId) {

        return addressRepository.findById(addressId);
    }

    public Address createAddress(AddressRequest request) {

        Address address = new Address();

        address.setUserId(request.getUserId());
        address.setAddressLine(request.getAddressLine());
        address.setArea(request.getArea());
        address.setCity(request.getCity());
        address.setState(request.getState());
        address.setPincode(request.getPincode());
        address.setLandmark(request.getLandmark());
        address.setDefaultAddress(request.getDefaultAddress());

        return addressRepository.save(address);
    }

    // ============================================================
    // SECURE GET ALL ADDRESSES
    // ============================================================

    public List<Address> getAddressesForLoggedInUser(String email) {

        User user = getUserByEmail(email);

        // ADMIN can see all addresses
        if ("ADMIN".equals(user.getRole())) {
            return addressRepository.findAll();
        }

        // CUSTOMER can see only their own addresses
        return addressRepository.findByUserId(user.getUserId());
    }

    // ============================================================
    // SECURE GET ADDRESS BY ID
    // ============================================================

    public Address getAddressByIdForLoggedInUser(
            Long addressId,
            String email) {

        User user = getUserByEmail(email);

        Address address = addressRepository.findById(addressId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Address does not exist"));

        // ADMIN can access any address
        if ("ADMIN".equals(user.getRole())) {
            return address;
        }

        // Other users can access only their own address
        if (!user.getUserId().equals(address.getUserId())) {
            throw new ResourceNotFoundException(
                    "You can access only your own address");
        }

        return address;
    }

    // ============================================================
    // SECURE CREATE ADDRESS
    // ============================================================

    public Address createAddressForLoggedInUser(
            AddressRequest request,
            String email) {

        User user = getUserByEmail(email);

        // CUSTOMER must create address for themselves
        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(request.getUserId())) {
                throw new ResourceNotFoundException(
                        "You can create an address only for yourself");
            }

        } else if (!"ADMIN".equals(user.getRole())) {

            throw new ResourceNotFoundException(
                    "Only customers and admins can create addresses");
        }

        return createAddress(request);
    }

    // ============================================================
    // HELPER METHOD
    // ============================================================

    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Logged-in user does not exist"));
    }
}