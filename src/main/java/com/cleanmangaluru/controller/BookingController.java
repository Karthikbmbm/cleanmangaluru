package com.cleanmangaluru.controller;

import com.cleanmangaluru.dto.BookingRequest;
import com.cleanmangaluru.dto.BookingStatusUpdateRequest;
import com.cleanmangaluru.dto.CleanerAssignmentRequest;
import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.BookingStatusHistory;
import com.cleanmangaluru.repository.BookingStatusHistoryRepository;
import com.cleanmangaluru.service.BookingService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;
    private final BookingStatusHistoryRepository bookingStatusHistoryRepository;

    public BookingController(
            BookingService bookingService,
            BookingStatusHistoryRepository bookingStatusHistoryRepository) {

        this.bookingService = bookingService;
        this.bookingStatusHistoryRepository = bookingStatusHistoryRepository;
    }

    @GetMapping
    public List<Booking> getAllBookings(Authentication authentication) {

        return bookingService.getBookingsForLoggedInUser(
                authentication.getName()
        );
    }

    @GetMapping("/customer/{customerId}")
    public List<Booking> getBookingsByCustomerId(
            @PathVariable Long customerId,
            Authentication authentication) {

        return bookingService.getBookingsByCustomerIdForLoggedInUser(
                customerId,
                authentication.getName()
        );
    }

    @GetMapping("/cleaner/{cleanerId}")
    public List<Booking> getBookingsByCleanerId(
            @PathVariable Long cleanerId,
            Authentication authentication) {

        return bookingService.getBookingsByCleanerIdForLoggedInUser(
                cleanerId,
                authentication.getName()
        );
    }

    @GetMapping("/{bookingId}")
    public Optional<Booking> getBookingById(
            @PathVariable Long bookingId,
            Authentication authentication) {

        return bookingService.getBookingByIdForLoggedInUser(
                bookingId,
                authentication.getName()
        );
    }

    @GetMapping("/{bookingId}/history")
    public List<BookingStatusHistory> getBookingHistory(
            @PathVariable Long bookingId,
            Authentication authentication) {

        return bookingService.getBookingHistoryForLoggedInUser(
                bookingId,
                authentication.getName()
        );
    }

    @PostMapping
    public Booking createBooking(
            @Valid @RequestBody BookingRequest request,
            Authentication authentication) {

        return bookingService.createBookingForLoggedInUser(
                request,
                authentication.getName()
        );
    }

    @PutMapping("/{bookingId}/cancel/{customerId}")
    public Booking cancelBooking(
            @PathVariable Long bookingId,
            @PathVariable Long customerId,
            Authentication authentication) {

        return bookingService.cancelBookingForLoggedInUser(
                bookingId,
                customerId,
                authentication.getName()
        );
    }

    @PutMapping("/{bookingId}/assign-cleaner")
    public Booking assignCleaner(
            @PathVariable Long bookingId,
            @Valid @RequestBody CleanerAssignmentRequest request,
            Authentication authentication) {

        return bookingService.assignCleanerForLoggedInUser(
                bookingId,
                request,
                authentication.getName()
        );
    }

    @PutMapping("/{bookingId}/status/{cleanerId}")
    public Booking updateBookingStatus(
            @PathVariable Long bookingId,
            @PathVariable Long cleanerId,
            @Valid @RequestBody BookingStatusUpdateRequest request,
            Authentication authentication) {

        return bookingService.updateBookingStatusForLoggedInUser(
                bookingId,
                cleanerId,
                request,
                authentication.getName()
        );
    }
}