
package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.CleanerAssignmentRequest;
import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.User;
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

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class BookingServiceAssignmentTest {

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
    private CleanerProfile cleaner;
    private User cleanerUser;
    private CleanerAssignmentRequest request;

    private static final Long BOOKING_ID = 100L;
    private static final Long CUSTOMER_ID = 16L;
    private static final Long CLEANER_ID = 3L;
    private static final Long CLEANER_USER_ID = 8L;
    private static final Long SERVICE_ID = 1L;

    @BeforeEach
    void setUp() {

        booking = new Booking();

        booking.setBookingId(BOOKING_ID);
        booking.setBookingNumber("BK-TEST100");
        booking.setCustomerId(CUSTOMER_ID);
        booking.setServiceId(SERVICE_ID);
        booking.setBookingDate(LocalDate.of(2027, 1, 15));
        booking.setBookingTime(LocalTime.of(10, 0));
        booking.setBookingStatus("PENDING");

        cleaner = new CleanerProfile();

        cleaner.setCleanerId(CLEANER_ID);
        cleaner.setUserId(CLEANER_USER_ID);
        cleaner.setVerificationStatus("VERIFIED");
        cleaner.setAvailable(true);

        cleanerUser = new User();

        cleanerUser.setUserId(CLEANER_USER_ID);
        cleanerUser.setRole("CLEANER");
        cleanerUser.setActive(true);

        request = new CleanerAssignmentRequest();
        request.setCleanerId(CLEANER_ID);
    }

    /**
     * Prepares an existing booking, cleaner profile,
     * and an eligible cleaner user account.
     */
    private void arrangeBookingAndValidCleaner() {

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(cleanerProfileRepository.findByCleanerIdForUpdate(CLEANER_ID))
                .thenReturn(Optional.of(cleaner));

        when(userRepository.findById(CLEANER_USER_ID))
                .thenReturn(Optional.of(cleanerUser));
    }

    /**
     * Test 1:
     * Successfully assign an available, verified cleaner
     * with an active CLEANER account.
     */
    @Test
    void shouldAssignAvailableVerifiedCleaner() {

        arrangeBookingAndValidCleaner();

        when(bookingRepository.findByCleanerIdAndBookingDate(
                CLEANER_ID,
                booking.getBookingDate()))
                .thenReturn(Collections.emptyList());

        com.cleanmangaluru.entity.Service service =
                new com.cleanmangaluru.entity.Service();

        service.setEstimatedDurationMinutes(60);

        when(serviceRepository.findById(SERVICE_ID))
                .thenReturn(Optional.of(service));

        when(bookingRepository.save(any(Booking.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Booking result = bookingService.assignCleaner(
                BOOKING_ID,
                request
        );

        assertEquals(CLEANER_ID, result.getCleanerId());

        // Assignment must not change the cleaner's availability preference.
        assertEquals(true, cleaner.getAvailable());

        verify(bookingRepository).save(booking);

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));

        verify(notificationService).createNotification(
                CUSTOMER_ID,
                "Cleaner Assigned",
                "A cleaner has been assigned to your booking BK-TEST100.",
                "CLEANER_ASSIGNED",
                BOOKING_ID
        );

        verify(notificationService).createNotification(
                CLEANER_USER_ID,
                "New Booking Assigned",
                "Booking BK-TEST100 has been assigned to you.",
                "BOOKING_ASSIGNED",
                BOOKING_ID
        );
    }

    /**
     * Test 2:
     * Reject assignment when the booking is not pending.
     */
    @Test
    void shouldRejectAssignmentWhenBookingIsNotPending() {

        booking.setBookingStatus("ACCEPTED");

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.assignCleaner(BOOKING_ID, request)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(cleanerProfileRepository, never())
                .findByCleanerIdForUpdate(CLEANER_ID);

        verify(bookingRepository, never())
                .save(any(Booking.class));
    }

    /**
     * Test 3:
     * Reject assignment when the cleaner is unavailable.
     */
    @Test
    void shouldRejectUnavailableCleaner() {

        cleaner.setAvailable(false);

        arrangeBookingAndValidCleaner();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.assignCleaner(BOOKING_ID, request)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));
    }

    /**
     * Test 4:
     * Reject assignment when the cleaner is not verified.
     */
    @Test
    void shouldRejectUnverifiedCleaner() {

        cleaner.setVerificationStatus("PENDING");

        arrangeBookingAndValidCleaner();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.assignCleaner(BOOKING_ID, request)
        );

        assertEquals(
                HttpStatus.BAD_REQUEST,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));
    }

    /**
     * Test 5:
     * Reject assignment when the booking does not exist.
     */
    @Test
    void shouldRejectAssignmentWhenBookingDoesNotExist() {

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.assignCleaner(BOOKING_ID, request)
        );

        verify(cleanerProfileRepository, never())
                .findByCleanerIdForUpdate(CLEANER_ID);

        verify(bookingRepository, never())
                .save(any(Booking.class));
    }

    /**
     * Test 6:
     * Reject assignment when the cleaner profile does not exist.
     */
    @Test
    void shouldRejectAssignmentWhenCleanerDoesNotExist() {

        when(bookingRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(cleanerProfileRepository.findByCleanerIdForUpdate(CLEANER_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> bookingService.assignCleaner(BOOKING_ID, request)
        );

        // User lookup must not happen when the cleaner profile is missing.
        verify(userRepository, never())
                .findById(CLEANER_USER_ID);

        verify(bookingRepository, never())
                .save(any(Booking.class));

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));
    }

    /**
     * Test 7:
     * Reject assignment when another active booking
     * overlaps the requested booking time.
     */
    @Test
    void shouldRejectOverlappingCleanerBooking() {

        arrangeBookingAndValidCleaner();

        Booking existingBooking = new Booking();

        existingBooking.setBookingId(200L);
        existingBooking.setCleanerId(CLEANER_ID);
        existingBooking.setServiceId(SERVICE_ID);
        existingBooking.setBookingDate(booking.getBookingDate());
        existingBooking.setBookingTime(LocalTime.of(10, 30));
        existingBooking.setBookingStatus("ACCEPTED");

        when(bookingRepository.findByCleanerIdAndBookingDate(
                CLEANER_ID,
                booking.getBookingDate()))
                .thenReturn(Collections.singletonList(existingBooking));

        com.cleanmangaluru.entity.Service service =
                new com.cleanmangaluru.entity.Service();

        service.setEstimatedDurationMinutes(60);

        when(serviceRepository.findById(SERVICE_ID))
                .thenReturn(Optional.of(service));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> bookingService.assignCleaner(BOOKING_ID, request)
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(bookingRepository, never())
                .save(any(Booking.class));

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));
    }
}
