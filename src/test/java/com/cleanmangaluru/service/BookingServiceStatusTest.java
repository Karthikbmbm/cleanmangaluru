
package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.BookingStatusUpdateRequest;
import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.BookingStatusHistory;
import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.exception.ResourceNotFoundException;
import com.cleanmangaluru.repository.AddressRepository;
import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.BookingStatusHistoryRepository;
import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.ServiceRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceStatusTest {

    // ============================================================
    // MOCK DEPENDENCIES
    // ============================================================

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

    // ============================================================
    // TEST DATA
    // ============================================================

    private Booking booking;

    private CleanerProfile cleaner;

    private static final Long BOOKING_ID = 100L;

    private static final Long CUSTOMER_ID = 16L;

    private static final Long CLEANER_ID = 3L;

    private static final Long CLEANER_USER_ID = 8L;

    @BeforeEach
    void setUp() {

        booking = new Booking();

        booking.setBookingId(BOOKING_ID);

        booking.setBookingNumber("BK-STATUS100");

        booking.setCustomerId(CUSTOMER_ID);

        booking.setCleanerId(CLEANER_ID);

        booking.setBookingStatus("PENDING");

        cleaner = new CleanerProfile();

        cleaner.setCleanerId(CLEANER_ID);

        cleaner.setUserId(CLEANER_USER_ID);

        cleaner.setVerificationStatus("VERIFIED");

        cleaner.setAvailable(false);

        cleaner.setTotalJobsCompleted(5);
    }

    // ============================================================
    // COMMON TEST METHODS
    // ============================================================

    private void arrangeBooking(String currentStatus) {

        booking.setBookingStatus(currentStatus);

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));
    }

    private void arrangeBookingSave() {

        when(bookingRepository.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void arrangeCleanerLookup() {

        when(cleanerProfileRepository.findById(CLEANER_ID))
                .thenReturn(Optional.of(cleaner));
    }

    private BookingStatusUpdateRequest createRequest(String status) {

        BookingStatusUpdateRequest request =
                new BookingStatusUpdateRequest();

        request.setBookingStatus(status);

        return request;
    }

    // ============================================================
    // TEST 1: PENDING -> ACCEPTED
    // ============================================================

    @Test
    void shouldAllowPendingToAccepted() {

        arrangeBooking("PENDING");

        arrangeBookingSave();

        arrangeCleanerLookup();

        Booking result = bookingService.updateBookingStatus(
                BOOKING_ID,
                CLEANER_ID,
                createRequest("ACCEPTED")
        );

        assertNotNull(result);

        assertEquals("ACCEPTED", result.getBookingStatus());

        verify(bookingRepository).save(booking);

        verify(bookingStatusHistoryRepository)
                .save(any(BookingStatusHistory.class));

        verify(notificationService).createNotification(
                CUSTOMER_ID,
                "Booking Accepted",
                "Your booking BK-STATUS100 has been accepted by the cleaner.",
                "BOOKING_ACCEPTED",
                BOOKING_ID
        );

        verify(notificationService).createNotification(
                CLEANER_USER_ID,
                "Booking Accepted",
                "You accepted booking BK-STATUS100.",
                "BOOKING_ACCEPTED_CLEANER",
                BOOKING_ID
        );
    }

    // ============================================================
    // TEST 2: ACCEPTED -> IN_PROGRESS
    // ============================================================

    @Test
    void shouldAllowAcceptedToInProgress() {

        arrangeBooking("ACCEPTED");

        arrangeBookingSave();

        arrangeCleanerLookup();

        Booking result = bookingService.updateBookingStatus(
                BOOKING_ID,
                CLEANER_ID,
                createRequest("IN_PROGRESS")
        );

        assertNotNull(result);

        assertEquals("IN_PROGRESS", result.getBookingStatus());

        verify(bookingRepository).save(booking);

        verify(bookingStatusHistoryRepository)
                .save(any(BookingStatusHistory.class));

        verify(notificationService).createNotification(
                CLEANER_USER_ID,
                "Cleaning Started",
                "You started cleaning for booking BK-STATUS100.",
                "CLEANING_STARTED",
                BOOKING_ID
        );

        verify(notificationService).createNotification(
                CUSTOMER_ID,
                "Cleaning Started",
                "Cleaning has started for booking BK-STATUS100.",
                "CLEANING_STARTED",
                BOOKING_ID
        );

        verify(paymentService, never())
                .createEarningIfEligible(BOOKING_ID);
    }

    // ============================================================
    // TEST 3: IN_PROGRESS -> COMPLETED
    // ============================================================

    @Test
    void shouldAllowInProgressToCompleted() {

        arrangeBooking("IN_PROGRESS");

        arrangeBookingSave();

        arrangeCleanerLookup();

        Booking result = bookingService.updateBookingStatus(
                BOOKING_ID,
                CLEANER_ID,
                createRequest("COMPLETED")
        );

        assertNotNull(result);

        assertEquals("COMPLETED", result.getBookingStatus());

        // Cleaner completed jobs should increase by one.

        assertEquals(
                6,
                cleaner.getTotalJobsCompleted()
        );

        // Current BookingService does not automatically change
        // the cleaner's availability during this operation.

        assertFalse(cleaner.getAvailable());

        // Earnings eligibility check must be triggered.

        verify(paymentService)
                .createEarningIfEligible(BOOKING_ID);

        // Booking must be saved.

        verify(bookingRepository).save(booking);

        // Booking history must be recorded.

        verify(bookingStatusHistoryRepository)
                .save(any(BookingStatusHistory.class));

        // Cleaner notification.

        verify(notificationService).createNotification(
                CLEANER_USER_ID,
                "Booking Completed",
                "Booking BK-STATUS100 has been completed successfully.",
                "BOOKING_COMPLETED",
                BOOKING_ID
        );

        // Customer notification.

        verify(notificationService).createNotification(
                CUSTOMER_ID,
                "Booking Completed",
                "Your booking BK-STATUS100 has been completed successfully.",
                "BOOKING_COMPLETED",
                BOOKING_ID
        );

        // Current implementation uses JPA dirty checking.
        // It does not explicitly call cleanerProfileRepository.save().

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));
    }

    // ============================================================
    // TEST 4: REJECT PENDING -> COMPLETED
    // ============================================================

    @Test
    void shouldRejectPendingToCompleted() {

        arrangeBooking("PENDING");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.updateBookingStatus(
                        BOOKING_ID,
                        CLEANER_ID,
                        createRequest("COMPLETED")
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));

        verify(paymentService, never())
                .createEarningIfEligible(BOOKING_ID);
    }

    // ============================================================
    // TEST 5: REJECT ACCEPTED -> COMPLETED
    // ============================================================

    @Test
    void shouldRejectAcceptedToCompleted() {

        arrangeBooking("ACCEPTED");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.updateBookingStatus(
                        BOOKING_ID,
                        CLEANER_ID,
                        createRequest("COMPLETED")
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));

        verify(paymentService, never())
                .createEarningIfEligible(BOOKING_ID);
    }

    // ============================================================
    // TEST 6: REJECT COMPLETED -> IN_PROGRESS
    // ============================================================

    @Test
    void shouldRejectCompletedToInProgress() {

        arrangeBooking("COMPLETED");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.updateBookingStatus(
                        BOOKING_ID,
                        CLEANER_ID,
                        createRequest("IN_PROGRESS")
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));
    }

    // ============================================================
    // TEST 7: REJECT ACCEPTED -> PENDING
    // ============================================================

    @Test
    void shouldRejectAcceptedToPending() {

        arrangeBooking("ACCEPTED");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.updateBookingStatus(
                        BOOKING_ID,
                        CLEANER_ID,
                        createRequest("PENDING")
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));
    }

    // ============================================================
    // TEST 8: REJECT UNSUPPORTED STATUS
    // ============================================================

    @Test
    void shouldRejectUnsupportedStatus() {

        arrangeBooking("PENDING");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.updateBookingStatus(
                        BOOKING_ID,
                        CLEANER_ID,
                        createRequest("CANCELLED")
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));
    }

    // ============================================================
    // TEST 9: REJECT WRONG CLEANER
    // ============================================================

    @Test
    void shouldRejectWrongCleaner() {

        arrangeBooking("PENDING");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.updateBookingStatus(
                        BOOKING_ID,
                        999L,
                        createRequest("ACCEPTED")
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));

        verify(cleanerProfileRepository, never())
                .findById(any(Long.class));
    }

    // ============================================================
    // TEST 10: REJECT NONEXISTENT BOOKING
    // ============================================================

    @Test
    void shouldRejectNonexistentBooking() {

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.updateBookingStatus(
                        BOOKING_ID,
                        CLEANER_ID,
                        createRequest("ACCEPTED")
                )
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));

        verify(paymentService, never())
                .createEarningIfEligible(BOOKING_ID);
    }

    // ============================================================
    // TEST 11: REJECT MISSING CLEANER PROFILE
    // ============================================================

    @Test
    void shouldRejectMissingCleanerProfile() {

        arrangeBooking("IN_PROGRESS");

        arrangeBookingSave();

        when(cleanerProfileRepository.findById(CLEANER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.updateBookingStatus(
                        BOOKING_ID,
                        CLEANER_ID,
                        createRequest("COMPLETED")
                )
        );

        /*
         * The current service saves the booking before looking up
         * the cleaner profile. In the real transactional method,
         * an unchecked exception normally rolls back that transaction.
         */

        verify(bookingRepository).save(booking);

        // Earnings must not be triggered after the failed lookup.

        verify(paymentService, never())
                .createEarningIfEligible(BOOKING_ID);

        // Notifications and history must not be saved.

        verify(bookingStatusHistoryRepository, never())
                .save(any(BookingStatusHistory.class));
    }
}
