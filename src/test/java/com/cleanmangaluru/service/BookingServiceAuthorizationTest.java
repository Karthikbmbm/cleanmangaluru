package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.BookingStatusUpdateRequest;
import com.cleanmangaluru.dto.CleanerAssignmentRequest;

import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.User;

import com.cleanmangaluru.repository.AddressRepository;
import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.BookingStatusHistoryRepository;
import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.ServiceRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceAuthorizationTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ServiceRepository serviceRepository;

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private BookingStatusHistoryRepository bookingStatusHistoryRepository;

    @Mock
    private CleanerProfileRepository cleanerProfileRepository;

    @Mock
    private NotificationService notificationService;

    @Mock
    private PaymentService paymentService;

    @InjectMocks
    private BookingService bookingService;

    private static final String CUSTOMER_EMAIL = "customer@test.com";
    private static final Long CUSTOMER_ID = 10L;
    private static final Long OTHER_CUSTOMER_ID = 20L;

    private static final Long CLEANER_USER_ID = 30L;
    private static final Long CLEANER_ID = 40L;
    private static final Long OTHER_CLEANER_ID = 50L;

    private static final Long BOOKING_ID = 100L;

    // ============================================================
    // TEST DATA
    // ============================================================

    private User createUser(Long userId, String role) {

        User user = new User();

        user.setUserId(userId);
        user.setEmail(CUSTOMER_EMAIL);
        user.setRole(role);
        user.setActive(true);

        return user;
    }

    private CleanerProfile createCleanerProfile(
            Long cleanerId,
            Long userId) {

        CleanerProfile profile = new CleanerProfile();

        profile.setCleanerId(cleanerId);
        profile.setUserId(userId);
        profile.setVerificationStatus("VERIFIED");
        profile.setAvailable(true);

        return profile;
    }

    private ResponseStatusException assertForbidden(
            org.junit.jupiter.api.function.Executable executable) {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                executable
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        return exception;
    }

    // ============================================================
    // TEST 1: CUSTOMER CANNOT ACCESS ANOTHER CUSTOMER'S BOOKINGS
    // ============================================================

    @Test
    void customerCannotAccessAnotherCustomersBookings() {

        User customer = createUser(CUSTOMER_ID, "CUSTOMER");

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        assertForbidden(() ->
                bookingService.getBookingsByCustomerIdForLoggedInUser(
                        OTHER_CUSTOMER_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(bookingRepository, never())
                .findByCustomerId(OTHER_CUSTOMER_ID);
    }

    // ============================================================
    // TEST 2: CLEANER CANNOT ACCESS ANOTHER CLEANER'S BOOKINGS
    // ============================================================

    @Test
    void cleanerCannotAccessAnotherCleanersBookings() {

        User cleanerUser = createUser(
                CLEANER_USER_ID,
                "CLEANER"
        );

        CleanerProfile profile = createCleanerProfile(
                CLEANER_ID,
                CLEANER_USER_ID
        );

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(cleanerUser));

        when(cleanerProfileRepository.findByUserId(CLEANER_USER_ID))
                .thenReturn(Optional.of(profile));

        assertForbidden(() ->
                bookingService.getBookingsByCleanerIdForLoggedInUser(
                        OTHER_CLEANER_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(bookingRepository, never())
                .findByCleanerId(OTHER_CLEANER_ID);
    }

    // ============================================================
    // TEST 3: CUSTOMER CANNOT CANCEL ANOTHER CUSTOMER'S BOOKING
    // ============================================================

    @Test
    void customerCannotCancelAnotherCustomersBooking() {

        User customer = createUser(CUSTOMER_ID, "CUSTOMER");

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        assertForbidden(() ->
                bookingService.cancelBookingForLoggedInUser(
                        BOOKING_ID,
                        OTHER_CUSTOMER_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(bookingRepository, never())
                .findByBookingIdForUpdate(BOOKING_ID);
    }

    // ============================================================
    // TEST 4: CLEANER CANNOT CANCEL CUSTOMER BOOKINGS
    // ============================================================

    @Test
    void cleanerCannotCancelCustomerBooking() {

        User cleaner = createUser(
                CLEANER_USER_ID,
                "CLEANER"
        );

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(cleaner));

        assertForbidden(() ->
                bookingService.cancelBookingForLoggedInUser(
                        BOOKING_ID,
                        CUSTOMER_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(bookingRepository, never())
                .findByBookingIdForUpdate(BOOKING_ID);
    }

    // ============================================================
    // TEST 5: CUSTOMER CANNOT ASSIGN CLEANERS
    // ============================================================

    @Test
    void customerCannotAssignCleaner() {

        User customer = createUser(CUSTOMER_ID, "CUSTOMER");

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        CleanerAssignmentRequest request =
                new CleanerAssignmentRequest();

        request.setCleanerId(CLEANER_ID);

        assertForbidden(() ->
                bookingService.assignCleanerForLoggedInUser(
                        BOOKING_ID,
                        request,
                        CUSTOMER_EMAIL
                )
        );

        verify(bookingRepository, never())
                .findByBookingIdForUpdate(BOOKING_ID);

        verify(cleanerProfileRepository, never())
                .findByCleanerIdForUpdate(CLEANER_ID);
    }

    // ============================================================
    // TEST 6: CLEANER CANNOT UPDATE USING ANOTHER CLEANER'S ID
    // ============================================================

    @Test
    void cleanerCannotUpdateBookingUsingAnotherCleanersId() {

        User cleanerUser = createUser(
                CLEANER_USER_ID,
                "CLEANER"
        );

        CleanerProfile profile = createCleanerProfile(
                CLEANER_ID,
                CLEANER_USER_ID
        );

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(cleanerUser));

        when(cleanerProfileRepository.findByUserId(CLEANER_USER_ID))
                .thenReturn(Optional.of(profile));

        assertForbidden(() ->
                bookingService.updateBookingStatusForLoggedInUser(
                        BOOKING_ID,
                        OTHER_CLEANER_ID,
                        new BookingStatusUpdateRequest(),
                        CUSTOMER_EMAIL
                )
        );

        verify(bookingRepository, never())
                .findByBookingIdForUpdate(BOOKING_ID);
    }

    // ============================================================
    // TEST 7: ONLY ADMIN CAN RETRY CLEANER ASSIGNMENT
    // ============================================================

    @Test
    void customerCannotRetryCleanerAssignment() {

        User customer = createUser(CUSTOMER_ID, "CUSTOMER");

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        assertForbidden(() ->
                bookingService.retryUnassignedBookingsForLoggedInUser(
                        CUSTOMER_EMAIL
                )
        );

        verify(bookingRepository, never())
                .findByBookingStatusAndCleanerIdIsNullOrderByBookingDateAscBookingTimeAsc(
                        "PENDING"
                );
    }

    // ============================================================
    // TEST 8: ONLY ADMIN CAN VIEW CLEANER RECOMMENDATIONS
    // ============================================================

    @Test
    void customerCannotViewCleanerRecommendations() {

        User customer = createUser(CUSTOMER_ID, "CUSTOMER");

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        assertForbidden(() ->
                bookingService.getRecommendedCleanersForLoggedInUser(
                        BOOKING_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(bookingRepository, never())
                .findById(BOOKING_ID);

        verify(cleanerProfileRepository, never())
                .findByVerificationStatusAndAvailable(
                        "VERIFIED",
                        true
                );
    }
}