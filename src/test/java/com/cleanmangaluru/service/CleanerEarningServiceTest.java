package com.cleanmangaluru.service;

import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.CleanerEarning;
import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.Payment;

import com.cleanmangaluru.exception.ResourceNotFoundException;

import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.CleanerEarningRepository;
import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.PaymentRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

import static org.mockito.ArgumentMatchers.any;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CleanerEarningServiceTest {

    @Mock
    private CleanerEarningRepository cleanerEarningRepository;

    @Mock
    private CleanerProfileRepository cleanerProfileRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @InjectMocks
    private CleanerEarningService cleanerEarningService;

    private static final Long BOOKING_ID = 28L;
    private static final Long CLEANER_ID = 6L;
    private static final Long PAYMENT_ID = 12L;
    private static final Long EARNING_ID = 6L;
    private static final Long USER_ID = 8L;
    private static final Long ADMIN_USER_ID = 1L;

    private static final BigDecimal AMOUNT =
            new BigDecimal("499.00");

    private static final String PAYOUT_REFERENCE =
            "TEST-UTR-123456";

    private CleanerEarning earning;
    private Booking booking;
    private Payment payment;

    @BeforeEach
    void setUp() {

        earning = new CleanerEarning();

        earning.setEarningId(EARNING_ID);
        earning.setBookingId(BOOKING_ID);
        earning.setCleanerId(CLEANER_ID);
        earning.setPaymentId(PAYMENT_ID);

        earning.setTotalAmount(AMOUNT);
        earning.setPlatformCommission(new BigDecimal("99.80"));
        earning.setCleanerAmount(new BigDecimal("399.20"));

        earning.setEarningStatus("PENDING");

        booking = new Booking();

        booking.setBookingId(BOOKING_ID);
        booking.setCleanerId(CLEANER_ID);
        booking.setBookingStatus("COMPLETED");
        booking.setServicePrice(AMOUNT);

        payment = new Payment();

        payment.setPaymentId(PAYMENT_ID);
        payment.setBookingId(BOOKING_ID);
        payment.setAmount(AMOUNT);
        payment.setPaymentStatus("SUCCESS");
        payment.setRefundStatus("NOT_REQUIRED");
    }

    // ============================================================
    // HELPER METHODS
    // ============================================================

    private void mockValidEarningCreation(
            Long bookingId,
            BigDecimal amount) {

        Booking testBooking = new Booking();

        testBooking.setBookingId(bookingId);
        testBooking.setCleanerId(CLEANER_ID);
        testBooking.setBookingStatus("COMPLETED");
        testBooking.setServicePrice(amount);

        Payment testPayment = new Payment();

        testPayment.setPaymentId(PAYMENT_ID);
        testPayment.setBookingId(bookingId);
        testPayment.setAmount(amount);
        testPayment.setPaymentStatus("SUCCESS");
        testPayment.setRefundStatus("NOT_REQUIRED");

        when(cleanerEarningRepository.findByBookingId(bookingId))
                .thenReturn(Optional.empty());

        when(bookingRepository.findById(bookingId))
                .thenReturn(Optional.of(testBooking));

        when(paymentRepository.findById(PAYMENT_ID))
                .thenReturn(Optional.of(testPayment));

        when(cleanerEarningRepository.save(any(CleanerEarning.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    private void mockValidPayout() {

        when(cleanerEarningRepository.findByIdForUpdate(EARNING_ID))
                .thenReturn(Optional.of(earning));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
    }

    private void mockBookingAndPaymentForDuplicateEarning() {

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(paymentRepository.findById(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
    }

    // ============================================================
    // TEST 1: COMMISSION CALCULATION
    // ============================================================

    @Test
    void shouldCalculateCommissionAndCleanerAmountCorrectly() {

        mockValidEarningCreation(BOOKING_ID, AMOUNT);

        CleanerEarning result = cleanerEarningService.createEarning(
                BOOKING_ID,
                CLEANER_ID,
                PAYMENT_ID,
                AMOUNT
        );

        assertNotNull(result);

        assertEquals(
                0,
                AMOUNT.compareTo(result.getTotalAmount())
        );

        assertEquals(
                0,
                new BigDecimal("99.80")
                        .compareTo(result.getPlatformCommission())
        );

        assertEquals(
                0,
                new BigDecimal("399.20")
                        .compareTo(result.getCleanerAmount())
        );

        assertEquals("PENDING", result.getEarningStatus());

        assertNotNull(result.getEarnedAt());

        verify(cleanerEarningRepository)
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 2: ROUNDING
    // ============================================================

    @Test
    void shouldRoundCommissionToTwoDecimalPlaces() {

        BigDecimal amount = new BigDecimal("100.03");

        mockValidEarningCreation(101L, amount);

        CleanerEarning result = cleanerEarningService.createEarning(
                101L,
                CLEANER_ID,
                PAYMENT_ID,
                amount
        );

        assertNotNull(result);

        assertEquals(
                0,
                new BigDecimal("20.01")
                        .compareTo(result.getPlatformCommission())
        );

        assertEquals(
                0,
                new BigDecimal("80.02")
                        .compareTo(result.getCleanerAmount())
        );
    }

    // ============================================================
    // TEST 3: PREVENT DUPLICATE EARNINGS
    // ============================================================

    @Test
    void shouldReturnExistingEarningForDuplicateBooking() {

        mockBookingAndPaymentForDuplicateEarning();

        when(cleanerEarningRepository.findByBookingId(BOOKING_ID))
                .thenReturn(Optional.of(earning));

        CleanerEarning result = cleanerEarningService.createEarning(
                BOOKING_ID,
                CLEANER_ID,
                PAYMENT_ID,
                AMOUNT
        );

        assertNotNull(result);
        assertSame(earning, result);

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 4: REJECT CONFLICTING DUPLICATE
    // ============================================================

    @Test
    void shouldRejectConflictingDuplicateEarning() {

        mockBookingAndPaymentForDuplicateEarning();

        earning.setPaymentId(99L);

        when(cleanerEarningRepository.findByBookingId(BOOKING_ID))
                .thenReturn(Optional.of(earning));

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.createEarning(
                        BOOKING_ID,
                        CLEANER_ID,
                        PAYMENT_ID,
                        AMOUNT
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 5: BOOKING MUST BE COMPLETED
    // ============================================================

    @Test
    void shouldRejectEarningForIncompleteBooking() {

        booking.setBookingStatus("IN_PROGRESS");

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.createEarning(
                        BOOKING_ID,
                        CLEANER_ID,
                        PAYMENT_ID,
                        AMOUNT
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 6: CLEANER MUST MATCH BOOKING
    // ============================================================

    @Test
    void shouldRejectEarningForWrongCleaner() {

        booking.setCleanerId(99L);

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.createEarning(
                        BOOKING_ID,
                        CLEANER_ID,
                        PAYMENT_ID,
                        AMOUNT
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 7: PAYMENT MUST BE SUCCESSFUL
    // ============================================================

    @Test
    void shouldRejectEarningForUnsuccessfulPayment() {

        payment.setPaymentStatus("PENDING");

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(paymentRepository.findById(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.createEarning(
                        BOOKING_ID,
                        CLEANER_ID,
                        PAYMENT_ID,
                        AMOUNT
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 8: PAYMENT AMOUNT MUST MATCH
    // ============================================================

    @Test
    void shouldRejectMismatchedPaymentAmount() {

        payment.setAmount(new BigDecimal("300.00"));

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(paymentRepository.findById(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.createEarning(
                        BOOKING_ID,
                        CLEANER_ID,
                        PAYMENT_ID,
                        AMOUNT
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 9: GET EARNINGS BY CLEANER
    // ============================================================

    @Test
    void shouldGetEarningsByCleaner() {

        when(cleanerEarningRepository.findByCleanerId(CLEANER_ID))
                .thenReturn(Arrays.asList(earning));

        var result =
                cleanerEarningService.getEarningsByCleaner(CLEANER_ID);

        assertEquals(1, result.size());

        assertEquals(
                CLEANER_ID,
                result.get(0).getCleanerId()
        );
    }

    // ============================================================
    // TEST 10: GET PENDING EARNINGS
    // ============================================================

    @Test
    void shouldGetPendingEarningsByCleaner() {

        when(cleanerEarningRepository.findByCleanerIdAndEarningStatus(
                CLEANER_ID,
                "PENDING"))
                .thenReturn(Arrays.asList(earning));

        var result =
                cleanerEarningService.getPendingEarningsByCleaner(
                        CLEANER_ID
                );

        assertEquals(1, result.size());

        assertEquals(
                "PENDING",
                result.get(0).getEarningStatus()
        );
    }

    // ============================================================
    // TEST 11: GET EARNING BY ID
    // ============================================================

    @Test
    void shouldGetEarningById() {

        when(cleanerEarningRepository.findById(EARNING_ID))
                .thenReturn(Optional.of(earning));

        CleanerEarning result =
                cleanerEarningService.getEarningById(EARNING_ID);

        assertEquals(EARNING_ID, result.getEarningId());
    }

    // ============================================================
    // TEST 12: REJECT MISSING EARNING
    // ============================================================

    @Test
    void shouldRejectMissingEarning() {

        when(cleanerEarningRepository.findById(EARNING_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerEarningService.getEarningById(EARNING_ID)
        );

        assertEquals(
                "Cleaner earning does not exist",
                exception.getMessage()
        );
    }

    // ============================================================
    // TEST 13: OWNERSHIP-SCOPED EARNING LOOKUP
    // ============================================================

    @Test
    void shouldGetEarningByIdForCleaner() {

        when(cleanerEarningRepository
                .findByEarningIdAndCleanerId(EARNING_ID, CLEANER_ID))
                .thenReturn(Optional.of(earning));

        CleanerEarning result =
                cleanerEarningService.getEarningByIdForCleaner(
                        EARNING_ID,
                        CLEANER_ID
                );

        assertNotNull(result);
        assertSame(earning, result);

        assertEquals(EARNING_ID, result.getEarningId());
        assertEquals(CLEANER_ID, result.getCleanerId());

        verify(cleanerEarningRepository)
                .findByEarningIdAndCleanerId(EARNING_ID, CLEANER_ID);

        verify(cleanerEarningRepository, never())
                .findById(EARNING_ID);
    }

    // ============================================================
    // TEST 14: PREVENT ACCESS TO ANOTHER CLEANER'S EARNING
    // ============================================================

    @Test
    void shouldRejectEarningOwnedByAnotherCleaner() {

        when(cleanerEarningRepository
                .findByEarningIdAndCleanerId(EARNING_ID, CLEANER_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerEarningService.getEarningByIdForCleaner(
                        EARNING_ID,
                        CLEANER_ID
                )
        );

        assertEquals(
                "Cleaner earning does not exist",
                exception.getMessage()
        );

        verify(cleanerEarningRepository)
                .findByEarningIdAndCleanerId(EARNING_ID, CLEANER_ID);

        verify(cleanerEarningRepository, never())
                .findById(EARNING_ID);
    }

    // ============================================================
    // TEST 15: GET CLEANER ID BY USER ID
    // ============================================================

    @Test
    void shouldGetCleanerIdByUserId() {

        CleanerProfile profile = new CleanerProfile();

        profile.setCleanerId(CLEANER_ID);
        profile.setUserId(USER_ID);

        when(cleanerProfileRepository.findByUserId(USER_ID))
                .thenReturn(Optional.of(profile));

        Long result =
                cleanerEarningService.getCleanerIdByUserId(USER_ID);

        assertEquals(CLEANER_ID, result);
    }

    // ============================================================
    // TEST 16: REJECT MISSING CLEANER PROFILE
    // ============================================================

    @Test
    void shouldRejectMissingCleanerProfile() {

        when(cleanerProfileRepository.findByUserId(USER_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerEarningService.getCleanerIdByUserId(USER_ID)
        );

        assertEquals(
                "Cleaner profile does not exist",
                exception.getMessage()
        );
    }

    // ============================================================
    // TEST 17: MARK EARNING AS PAID
    // ============================================================

    @Test
    void shouldMarkEarningAsPaid() {

        mockValidPayout();

        when(cleanerEarningRepository.save(any(CleanerEarning.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        CleanerEarning result =
                cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        ADMIN_USER_ID
                );

        assertNotNull(result);

        assertEquals("PAID", result.getEarningStatus());

        assertEquals(
                PAYOUT_REFERENCE,
                result.getPayoutReference()
        );

        assertNotNull(result.getPaidAt());

        assertEquals(
                ADMIN_USER_ID,
                result.getPaidByAdminId()
        );

        verify(cleanerEarningRepository).save(earning);
    }

    // ============================================================
    // TEST 18: REJECT PAYOUT FOR UNSUCCESSFUL PAYMENT
    // ============================================================

    @Test
    void shouldRejectPayoutForUnsuccessfulPayment() {

        payment.setPaymentStatus("PENDING");

        mockValidPayout();

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        ADMIN_USER_ID
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 19: REJECT PAYOUT WHEN PAYMENT IS REFUNDED
    // ============================================================

    @Test
    void shouldRejectPayoutForRefundedPayment() {

        payment.setRefundStatus("COMPLETED");

        mockValidPayout();

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        ADMIN_USER_ID
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 20: REJECT DUPLICATE PAYOUT REFERENCE
    // ============================================================

    @Test
    void shouldRejectDuplicatePayoutReference() {

        when(cleanerEarningRepository.findByIdForUpdate(EARNING_ID))
                .thenReturn(Optional.of(earning));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        when(cleanerEarningRepository
                .existsByPayoutReferenceAndEarningIdNot(
                        PAYOUT_REFERENCE,
                        EARNING_ID))
                .thenReturn(true);

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        ADMIN_USER_ID
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 21: ALLOW IDEMPOTENT PAYOUT RETRY
    // ============================================================

    @Test
    void shouldReturnAlreadyPaidEarningForSamePayoutReference() {

        earning.setEarningStatus("PAID");
        earning.setPayoutReference(PAYOUT_REFERENCE);

        mockValidPayout();

        CleanerEarning result =
                cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        ADMIN_USER_ID
                );

        assertEquals("PAID", result.getEarningStatus());

        assertEquals(
                PAYOUT_REFERENCE,
                result.getPayoutReference()
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 22: REJECT DIFFERENT REFERENCE FOR PAID EARNING
    // ============================================================

    @Test
    void shouldRejectDifferentPayoutReferenceForAlreadyPaidEarning() {

        earning.setEarningStatus("PAID");
        earning.setPayoutReference("OLD-UTR-123");

        mockValidPayout();

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        ADMIN_USER_ID
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 23: REJECT PAYOUT WHEN EARNING DOES NOT EXIST
    // ============================================================

    @Test
    void shouldRejectPayoutForMissingEarning() {

        when(cleanerEarningRepository.findByIdForUpdate(EARNING_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        ADMIN_USER_ID
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 24: EARNING AMOUNT MUST MATCH BOOKING PRICE
    // ============================================================

    @Test
    void shouldRejectEarningWhenAmountDoesNotMatchBookingPrice() {

        booking.setServicePrice(new BigDecimal("500.00"));

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.createEarning(
                        BOOKING_ID,
                        CLEANER_ID,
                        PAYMENT_ID,
                        AMOUNT
                )
        );

        verify(paymentRepository, never()).findById(PAYMENT_ID);

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 25: REJECT MISSING BOOKING
    // ============================================================

    @Test
    void shouldRejectEarningForMissingBooking() {

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerEarningService.createEarning(
                        BOOKING_ID,
                        CLEANER_ID,
                        PAYMENT_ID,
                        AMOUNT
                )
        );

        assertEquals("Booking does not exist", exception.getMessage());

        verify(paymentRepository, never()).findById(PAYMENT_ID);
    }

    // ============================================================
    // TEST 26: REJECT MISSING PAYMENT
    // ============================================================

    @Test
    void shouldRejectEarningForMissingPayment() {

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(paymentRepository.findById(PAYMENT_ID))
                .thenReturn(Optional.empty());

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerEarningService.createEarning(
                        BOOKING_ID,
                        CLEANER_ID,
                        PAYMENT_ID,
                        AMOUNT
                )
        );

        assertEquals("Payment does not exist", exception.getMessage());

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 27: PAYMENT MUST BELONG TO BOOKING
    // ============================================================

    @Test
    void shouldRejectPaymentBelongingToAnotherBooking() {

        payment.setBookingId(999L);

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.of(booking));

        when(paymentRepository.findById(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.createEarning(
                        BOOKING_ID,
                        CLEANER_ID,
                        PAYMENT_ID,
                        AMOUNT
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 28: REJECT INVALID ADMINISTRATOR ID
    // ============================================================

    @Test
    void shouldRejectInvalidAdministratorId() {

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        0L
                )
        );

        verify(cleanerEarningRepository, never())
                .findByIdForUpdate(EARNING_ID);
    }

    // ============================================================
    // TEST 29: REJECT BLANK PAYOUT REFERENCE
    // ============================================================

    @Test
    void shouldRejectBlankPayoutReference() {

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        "   ",
                        ADMIN_USER_ID
                )
        );

        verify(cleanerEarningRepository, never())
                .findByIdForUpdate(EARNING_ID);
    }

    // ============================================================
    // TEST 30: REJECT PAYOUT REFERENCE LONGER THAN 100 CHARACTERS
    // ============================================================

    @Test
    void shouldRejectOverlongPayoutReference() {

        String reference = "A".repeat(101);

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        reference,
                        ADMIN_USER_ID
                )
        );

        verify(cleanerEarningRepository, never())
                .findByIdForUpdate(EARNING_ID);
    }

    // ============================================================
    // TEST 31: PAYOUT AMOUNT MUST MATCH PAYMENT
    // ============================================================

    @Test
    void shouldRejectPayoutWhenPaymentAmountDoesNotMatchEarning() {

        payment.setAmount(new BigDecimal("300.00"));

        mockValidPayout();

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        ADMIN_USER_ID
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }

    // ============================================================
    // TEST 32 AND 33: BLOCK PAYOUT FOR UNRESOLVED REFUNDS
    // ============================================================

    @ParameterizedTest
    @CsvSource({
            "PENDING",
            "PROCESSING"
    })
    void shouldRejectPayoutForUnresolvedRefund(
            String refundStatus) {

        payment.setRefundStatus(refundStatus);

        mockValidPayout();

        assertThrows(
                IllegalStateException.class,
                () -> cleanerEarningService.markEarningAsPaid(
                        EARNING_ID,
                        PAYOUT_REFERENCE,
                        ADMIN_USER_ID
                )
        );

        verify(cleanerEarningRepository, never())
                .save(any(CleanerEarning.class));
    }
}