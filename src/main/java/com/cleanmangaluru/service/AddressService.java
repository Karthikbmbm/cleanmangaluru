
package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.AddressRequest;
import com.cleanmangaluru.entity.Address;
import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.User;

import com.cleanmangaluru.exception.ForbiddenOperationException;
import com.cleanmangaluru.exception.ResourceNotFoundException;

import com.cleanmangaluru.repository.AddressRepository;
import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Service
public class AddressService {

    private final AddressRepository addressRepository;
    private final UserRepository userRepository;
    private final BookingRepository bookingRepository;
    private final CleanerProfileRepository cleanerProfileRepository;

    public AddressService(
            AddressRepository addressRepository,
            UserRepository userRepository,
            BookingRepository bookingRepository,
            CleanerProfileRepository cleanerProfileRepository) {

        this.addressRepository = addressRepository;
        this.userRepository = userRepository;
        this.bookingRepository = bookingRepository;
        this.cleanerProfileRepository = cleanerProfileRepository;
    }

    // ============================================================
    // EXISTING GENERAL METHODS
    // ============================================================

    public List<Address> getAllAddresses() {

        return addressRepository.findAll();
    }

    public Optional<Address> getAddressById(Long addressId) {

        return addressRepository.findById(addressId);
    }

    // ============================================================
    // INTERNAL CREATE ADDRESS
    // ============================================================

    private Address createAddress(AddressRequest request) {

        Address address = new Address();

        address.setUserId(request.getUserId());
        address.setAddressLine(request.getAddressLine());
        address.setArea(request.getArea());
        address.setCity(request.getCity());
        address.setState(request.getState());
        address.setPincode(request.getPincode());
        address.setLandmark(request.getLandmark());

        address.setDefaultAddress(
                Boolean.TRUE.equals(request.getDefaultAddress())
        );

        return addressRepository.save(address);
    }

    // ============================================================
    // SECURE GET ALL ADDRESSES
    // ============================================================

    public List<Address> getAddressesForLoggedInUser(String email) {

        User user = getUserByEmail(email);

        // ADMIN can see all addresses.
        if ("ADMIN".equals(user.getRole())) {

            return addressRepository.findAll();
        }

        // CUSTOMER can see only their own addresses.
        if ("CUSTOMER".equals(user.getRole())) {

            return addressRepository.findByUserId(user.getUserId());
        }

        throw new ForbiddenOperationException(
                "You are not allowed to access saved addresses"
        );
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
                                "Address does not exist"
                        )
                );

        // ADMIN can access any address.
        if ("ADMIN".equals(user.getRole())) {

            return address;
        }

        // CUSTOMER can access only their own address.
        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(address.getUserId())) {

                throw new ForbiddenOperationException(
                        "You can access only your own address"
                );
            }

            return address;
        }

        throw new ForbiddenOperationException(
                "You are not allowed to access this address"
        );
    }

    // ============================================================
    // SECURE GET ADDRESS FOR BOOKING
    // ============================================================

    public Address getAddressForBookingForLoggedInUser(
            Long bookingId,
            String email) {

        User user = getUserByEmail(email);

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"
                        )
                );

        // ========================================================
        // ADMIN
        // ========================================================

        if ("ADMIN".equals(user.getRole())) {

            return getBookingAddress(booking);
        }

        // ========================================================
        // CUSTOMER
        // ========================================================

        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(booking.getCustomerId())) {

                throw new ForbiddenOperationException(
                        "You can access only your own booking address"
                );
            }

            return getBookingAddress(booking);
        }

        // ========================================================
        // CLEANER
        // ========================================================

        if ("CLEANER".equals(user.getRole())) {

            if (booking.getCleanerId() == null) {

                throw new ForbiddenOperationException(
                        "No cleaner is assigned to this booking"
                );
            }

            CleanerProfile cleanerProfile =
                    cleanerProfileRepository.findByUserId(user.getUserId())
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile does not exist"
                                    )
                            );

            // Cleaner can access address only for their assigned booking.
            if (!cleanerProfile.getCleanerId()
                    .equals(booking.getCleanerId())) {

                throw new ForbiddenOperationException(
                        "You can access the address only for your assigned booking"
                );
            }

            return getBookingAddress(booking);
        }

        throw new ForbiddenOperationException(
                "You are not authorized to access this booking address"
        );
    }

    // ============================================================
    // GET BOOKING ADDRESS
    // ============================================================

    private Address getBookingAddress(Booking booking) {

        if (booking.getAddressId() == null) {

            throw new ResourceNotFoundException(
                    "No address is associated with this booking"
            );
        }

        return addressRepository.findById(booking.getAddressId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Address does not exist"
                        )
                );
    }

    // ============================================================
    // SECURE CREATE ADDRESS WITH DEFAULT ADDRESS MANAGEMENT
    // ============================================================

    @Transactional
    public Address createAddressForLoggedInUser(
            AddressRequest request,
            String email) {

        User user = getUserByEmail(email);

        // CUSTOMER must create an address for themselves.
        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(request.getUserId())) {

                throw new ForbiddenOperationException(
                        "You can create an address only for yourself"
                );
            }

        } else if (!"ADMIN".equals(user.getRole())) {

            throw new ForbiddenOperationException(
                    "Only customers and admins can create addresses"
            );
        }

        // Lock the address owner's user row.
        // This serializes address changes for the same user.
        User addressOwner = userRepository
                .findByUserIdForUpdate(request.getUserId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User associated with address does not exist"
                        )
                );

        // If the new address is marked as default,
        // remove the default flag from existing addresses.
        if (Boolean.TRUE.equals(request.getDefaultAddress())) {

            List<Address> existingDefaults =
                    addressRepository.findByUserIdAndDefaultAddressTrue(
                            addressOwner.getUserId()
                    );

            for (Address existingAddress : existingDefaults) {

                existingAddress.setDefaultAddress(false);
            }

            // Save previous addresses with defaultAddress = false.
            addressRepository.saveAll(existingDefaults);
        }

        // Create the new address.
        return createAddress(request);
    }

    // ============================================================
    // HELPER METHOD
    // ============================================================

    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Logged-in user does not exist"
                        )
                );
    }
}
