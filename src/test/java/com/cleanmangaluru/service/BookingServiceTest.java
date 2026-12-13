
package com.cleanmangaluru.service;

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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceTest {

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

    private Booking booking;

    private static final Long BOOKING_ID = 30L;
    private static final Long CUSTOMER_ID = 16L;
    private static final Long CLEANER_ID = 3L;
    private static final Long CLEANER_USER_ID = 8L;

    @BeforeEach
    void setUp() {

        booking = new Booking();

        booking.setBookingId(BOOKING_ID);
        booking.setBookingNumber("BK-TEST1234");
        booking.setCustomerId(CUSTOMER_ID);
        booking.setBookingStatus("PENDING");
        booking.setCleanerId(null);
    }

    // ============================================================
    // TEST 1: CANCEL PENDING BOOKING
    // ============================================================

    @Test
    void shouldCancelPendingBooking() {

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(bookingRepository.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Booking result = bookingService.cancelBooking(
                BOOKING_ID,
                CUSTOMER_ID
        );

        assertNotNull(result);

        assertEquals("CANCELLED", result.getBookingStatus());

        verify(bookingRepository).save(booking);

        verify(bookingStatusHistoryRepository).save(
                any(BookingStatusHistory.class)
        );

        verify(notificationService, times(1)).createNotification(
                CUSTOMER_ID,
                "Booking Cancelled",
                "Your booking BK-TEST1234 has been cancelled successfully.",
                "BOOKING_CANCELLED",
                BOOKING_ID
        );
    }

    // ============================================================
    // TEST 2: CANCEL ACCEPTED BOOKING
    // ============================================================

    @Test
    void shouldCancelAcceptedBooking() {

        booking.setBookingStatus("ACCEPTED");

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(bookingRepository.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Booking result = bookingService.cancelBooking(
                BOOKING_ID,
                CUSTOMER_ID
        );

        assertEquals("CANCELLED", result.getBookingStatus());

        verify(bookingStatusHistoryRepository).save(
                any(BookingStatusHistory.class)
        );

        verify(notificationService).createNotification(
                CUSTOMER_ID,
                "Booking Cancelled",
                "Your booking BK-TEST1234 has been cancelled successfully.",
                "BOOKING_CANCELLED",
                BOOKING_ID
        );
    }

    // ============================================================
    // TEST 3: NOTIFY VERIFIED CLEANER WITHOUT CHANGING AVAILABILITY
    // ============================================================

    @Test
    void shouldNotifyVerifiedCleanerWithoutChangingAvailabilityWhenBookingIsCancelled() {

        booking.setBookingStatus("ACCEPTED");
        booking.setCleanerId(CLEANER_ID);

        CleanerProfile cleaner = new CleanerProfile();

        cleaner.setCleanerId(CLEANER_ID);
        cleaner.setUserId(CLEANER_USER_ID);
        cleaner.setVerificationStatus("VERIFIED");
        cleaner.setAvailable(false);

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(cleanerProfileRepository.findById(CLEANER_ID))
                .thenReturn(Optional.of(cleaner));

        when(bookingRepository.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Booking result = bookingService.cancelBooking(
                BOOKING_ID,
                CUSTOMER_ID
        );

        assertEquals("CANCELLED", result.getBookingStatus());

        // Cancellation does not automatically change cleaner availability.
        assertEquals(false, cleaner.getAvailable());

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));

        verify(notificationService).createNotification(
                CLEANER_USER_ID,
                "Booking Cancelled",
                "Booking BK-TEST1234 has been cancelled.",
                "BOOKING_CANCELLED",
                BOOKING_ID
        );

        verify(notificationService).createNotification(
                CUSTOMER_ID,
                "Booking Cancelled",
                "Your booking BK-TEST1234 has been cancelled successfully.",
                "BOOKING_CANCELLED",
                BOOKING_ID
        );
    }

    // ============================================================
    // TEST 4: REJECT CANCELLATION OF IN-PROGRESS BOOKING
    // ============================================================

    @Test
    void shouldRejectCancellationOfInProgressBooking() {

        booking.setBookingStatus("IN_PROGRESS");

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.cancelBooking(
                        BOOKING_ID,
                        CUSTOMER_ID
                )
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        assertEquals(
                "Only pending or accepted bookings can be cancelled. "
                        + "In-progress or completed bookings cannot be cancelled.",
                exception.getReason()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));
    }

    // ============================================================
    // TEST 5: REJECT CANCELLATION OF COMPLETED BOOKING
    // ============================================================

    @Test
    void shouldRejectCancellationOfCompletedBooking() {

        booking.setBookingStatus("COMPLETED");

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.cancelBooking(
                        BOOKING_ID,
                        CUSTOMER_ID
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
    // TEST 6: REJECT CANCELLATION OF ALREADY CANCELLED BOOKING
    // ============================================================

    @Test
    void shouldRejectCancellationOfAlreadyCancelledBooking() {

        booking.setBookingStatus("CANCELLED");

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.cancelBooking(
                        BOOKING_ID,
                        CUSTOMER_ID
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
    // TEST 7: REJECT CANCELLATION BY WRONG CUSTOMER
    // ============================================================

    @Test
    void shouldRejectCancellationByWrongCustomer() {

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.cancelBooking(
                        BOOKING_ID,
                        999L
                )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        assertEquals(
                "Booking does not belong to the selected customer",
                exception.getReason()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));
    }

    // ============================================================
    // TEST 8: REJECT CANCELLATION WHEN BOOKING DOES NOT EXIST
    // ============================================================

    @Test
    void shouldRejectCancellationWhenBookingDoesNotExist() {

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.cancelBooking(
                        BOOKING_ID,
                        CUSTOMER_ID
                )
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));

        verify(notificationService, never()).createNotification(
                any(),
                any(),
                any(),
                any(),
                any()
        );
    }
}
