package com.cleanmangaluru.controller;

import com.cleanmangaluru.dto.BookingRequest;
import com.cleanmangaluru.dto.BookingStatusUpdateRequest;
import com.cleanmangaluru.dto.CleanerAssignmentRequest;

import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.BookingStatusHistory;
import com.cleanmangaluru.entity.CleanerProfile;

import com.cleanmangaluru.repository.BookingStatusHistoryRepository;
import com.cleanmangaluru.service.BookingService;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/bookings")
public class BookingController {

    private final BookingService bookingService;

    private final BookingStatusHistoryRepository
            bookingStatusHistoryRepository;

    public BookingController(
            BookingService bookingService,
            BookingStatusHistoryRepository
                    bookingStatusHistoryRepository) {

        this.bookingService = bookingService;
        this.bookingStatusHistoryRepository =
                bookingStatusHistoryRepository;
    }

    // ============================================================
    // GET BOOKINGS FOR LOGGED-IN USER
    // ============================================================

    @GetMapping
    public List<Booking> getAllBookings(
            Authentication authentication) {

        return bookingService.getBookingsForLoggedInUser(
                authentication.getName()
        );
    }

    // ============================================================
    // GET CUSTOMER BOOKINGS
    // ============================================================

    @GetMapping("/customer/{customerId}")
    public List<Booking> getBookingsByCustomerId(
            @PathVariable Long customerId,
            Authentication authentication) {

        return bookingService.getBookingsByCustomerIdForLoggedInUser(
                customerId,
                authentication.getName()
        );
    }

    // ============================================================
    // GET CLEANER BOOKINGS
    // ============================================================

    @GetMapping("/cleaner/{cleanerId}")
    public List<Booking> getBookingsByCleanerId(
            @PathVariable Long cleanerId,
            Authentication authentication) {

        return bookingService.getBookingsByCleanerIdForLoggedInUser(
                cleanerId,
                authentication.getName()
        );
    }

    // ============================================================
    // GET SINGLE BOOKING
    // ============================================================

    @GetMapping("/{bookingId}")
    public Optional<Booking> getBookingById(
            @PathVariable Long bookingId,
            Authentication authentication) {

        return bookingService.getBookingByIdForLoggedInUser(
                bookingId,
                authentication.getName()
        );
    }

    // ============================================================
    // GET BOOKING STATUS HISTORY
    // ============================================================

    @GetMapping("/{bookingId}/history")
    public List<BookingStatusHistory> getBookingHistory(
            @PathVariable Long bookingId,
            Authentication authentication) {

        return bookingService.getBookingHistoryForLoggedInUser(
                bookingId,
                authentication.getName()
        );
    }

    // ============================================================
    // CREATE BOOKING
    // ============================================================

    @PostMapping
    public Booking createBooking(
            @Valid @RequestBody BookingRequest request,
            Authentication authentication) {

        return bookingService.createBookingForLoggedInUser(
                request,
                authentication.getName()
        );
    }

    // ============================================================
    // CANCEL BOOKING
    // ============================================================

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

    // ============================================================
    // SMART CLEANER RECOMMENDATIONS
    // ADMIN ONLY
    // ============================================================

    @GetMapping("/{bookingId}/recommended-cleaners")
    public List<CleanerProfile> getRecommendedCleaners(
            @PathVariable Long bookingId,
            Authentication authentication) {

        return bookingService.getRecommendedCleanersForLoggedInUser(
                bookingId,
                authentication.getName()
        );
    }

    // ============================================================
    // ASSIGN CLEANER
    // ADMIN ONLY
    // ============================================================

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

    // ============================================================
    // UPDATE BOOKING STATUS
    // CLEANER ONLY
    // ============================================================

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

    // ============================================================
    // RETRY AUTOMATIC CLEANER ASSIGNMENT
    // ADMIN ONLY
    // ============================================================

    @PostMapping("/retry-cleaner-assignment")
    public ResponseEntity<Map<String, Object>> retryCleanerAssignment(
            Authentication authentication) {

        // Verify that authentication exists.
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication.getName() == null) {

            return ResponseEntity
                    .status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of(
                            "message",
                            "Authentication is required"
                    ));
        }

        // BookingService verifies that the user has the ADMIN role.
        int assignedCount =
                bookingService.retryUnassignedBookingsForLoggedInUser(
                        authentication.getName()
                );

        return ResponseEntity.ok(
                Map.of(
                        "message",
                        "Cleaner assignment retry completed",
                        "assignedCount",
                        assignedCount
                )
        );
    }
}