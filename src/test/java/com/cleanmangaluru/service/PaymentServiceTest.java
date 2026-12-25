
package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.PaymentStatusRequest;
import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.Payment;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.exception.ForbiddenOperationException;
import com.cleanmangaluru.exception.ResourceNotFoundException;
import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.PaymentRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import static org.mockito.ArgumentMatchers.any;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CleanerEarningService cleanerEarningService;

    @Mock
    private Environment environment;

    @InjectMocks
    private PaymentService paymentService;

    private User admin;
    private Payment payment;

    private static final Long PAYMENT_ID = 13L;
    private static final Long BOOKING_ID = 30L;

    private static final Long CUSTOMER_ID = 10L;
    private static final Long OTHER_CUSTOMER_ID = 20L;

    private static final String ADMIN_EMAIL = "admin@test.com";
    private static final String CUSTOMER_EMAIL = "customer@test.com";
    private static final String CLEANER_EMAIL = "cleaner@test.com";

    private static final BigDecimal PAYMENT_AMOUNT =
            new BigDecimal("1500.00");

    @BeforeEach
    void setUp() {

        admin = new User();
        admin.setUserId(1L);
        admin.setEmail(ADMIN_EMAIL);
        admin.setRole("ADMIN");

        payment = new Payment();
        payment.setPaymentId(PAYMENT_ID);
        payment.setBookingId(BOOKING_ID);
        payment.setPaymentStatus("PENDING");
        payment.setAmount(PAYMENT_AMOUNT);
        payment.setRefundStatus("PENDING");
    }

    // ============================================================
    // COMMON TEST HELPERS
    // ============================================================

    private void arrangeAdminAndPayment(String currentRefundStatus) {

        admin.setRole("ADMIN");
        payment.setRefundStatus(currentRefundStatus);

        when(userRepository.findByEmail(ADMIN_EMAIL))
                .thenReturn(Optional.of(admin));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
    }

    private User createUser(
            Long userId,
            String email,
            String role) {

        User user = new User();

        user.setUserId(userId);
        user.setEmail(email);
        user.setRole(role);
        user.setActive(true);

        return user;
    }

    private Booking createBooking(
            Long customerId,
            String bookingStatus,
            BigDecimal servicePrice) {

        Booking booking = new Booking();

        booking.setCustomerId(customerId);
        booking.setBookingStatus(bookingStatus);
        booking.setServicePrice(servicePrice);

        return booking;
    }

    private void arrangeLocalProfile(User user) {

        when(environment.acceptsProfiles(any(Profiles.class)))
                .thenReturn(true);

        when(userRepository.findByEmail(user.getEmail()))
                .thenReturn(Optional.of(user));
    }

    private void arrangePayment() {

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));
    }

    private void arrangeBooking(Booking booking) {

        when(bookingRepository.findById(BOOKING_ID))
                .thenReturn(Optional.of(booking));
    }

    private void arrangePaymentSave() {

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    // ============================================================
    // REFUND STATUS TESTS
    // ============================================================

    @ParameterizedTest(name = "{0} -> {1} should be accepted")
    @CsvSource({
            "PENDING, PROCESSING",
            "PENDING, FAILED",
            "PROCESSING, FAILED",
            "FAILED, PROCESSING"
    })
    void shouldAllowValidRefundTransitions(
            String currentStatus,
            String requestedStatus) {

        arrangeAdminAndPayment(currentStatus);

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Payment result = paymentService.updateRefundTrackingStatus(
                PAYMENT_ID,
                requestedStatus,
                ADMIN_EMAIL
        );

        assertEquals(requestedStatus, result.getRefundStatus());

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);
        verify(paymentRepository).save(payment);
    }

    @ParameterizedTest(name = "{0} -> {1} should be rejected")
    @CsvSource({
            "PROCESSING, PROCESSING",
            "FAILED, FAILED",
            "PENDING, PENDING",
            "NOT_REQUIRED, PROCESSING",
            "NOT_REQUIRED, FAILED"
    })
    void shouldRejectInvalidRefundTransitions(
            String currentStatus,
            String requestedStatus) {

        arrangeAdminAndPayment(currentStatus);

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.updateRefundTrackingStatus(
                        PAYMENT_ID,
                        requestedStatus,
                        ADMIN_EMAIL
                )
        );

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void shouldRejectManualCompletedStatus() {

        arrangeAdminAndPayment("PROCESSING");

        ResourceNotFoundException exception = assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.updateRefundTrackingStatus(
                        PAYMENT_ID,
                        "COMPLETED",
                        ADMIN_EMAIL
                )
        );

        assertEquals(
                "Refund status must be PROCESSING or FAILED",
                exception.getMessage()
        );

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);
    }

    @Test
    void shouldRejectCustomerUpdatingRefundStatus() {

        admin.setRole("CUSTOMER");
        payment.setRefundStatus("PROCESSING");

        when(userRepository.findByEmail(ADMIN_EMAIL))
                .thenReturn(Optional.of(admin));

        assertThrows(
                ForbiddenOperationException.class,
                () -> paymentService.updateRefundTrackingStatus(
                        PAYMENT_ID,
                        "FAILED",
                        ADMIN_EMAIL
                )
        );

        verify(paymentRepository, never())
                .findByIdForUpdate(PAYMENT_ID);
    }

    // ============================================================
    // LOCAL PAYMENT SIMULATION TESTS
    // ============================================================

    @Test
    void customerCanSimulateOwnPendingPayment() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                CUSTOMER_ID,
                "PENDING",
                PAYMENT_AMOUNT
        );

        arrangeLocalProfile(customer);
        arrangePayment();
        arrangeBooking(booking);
        arrangePaymentSave();

        Payment result =
                paymentService.simulatePaymentSuccessForLoggedInUser(
                        PAYMENT_ID,
                        CUSTOMER_EMAIL
                );

        assertEquals("SUCCESS", result.getPaymentStatus());
        assertNotNull(result.getPaidAt());

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);
        verify(paymentRepository).save(payment);

        verify(cleanerEarningService, never())
                .createEarning(
                        any(),
                        any(),
                        any(),
                        any()
                );
    }

    @Test
    void customerCannotSimulateAnotherCustomersPayment() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                OTHER_CUSTOMER_ID,
                "PENDING",
                PAYMENT_AMOUNT
        );

        arrangeLocalProfile(customer);
        arrangePayment();
        arrangeBooking(booking);

        assertThrows(
                ForbiddenOperationException.class,
                () -> paymentService.simulatePaymentSuccessForLoggedInUser(
                        PAYMENT_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void cleanerCannotSimulatePaymentSuccess() {

        User cleaner = createUser(
                50L,
                CLEANER_EMAIL,
                "CLEANER"
        );

        arrangeLocalProfile(cleaner);

        assertThrows(
                ForbiddenOperationException.class,
                () -> paymentService.simulatePaymentSuccessForLoggedInUser(
                        PAYMENT_ID,
                        CLEANER_EMAIL
                )
        );

        verify(paymentRepository, never())
                .findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void adminCanSimulatePendingPayment() {

        Booking booking = createBooking(
                CUSTOMER_ID,
                "PENDING",
                PAYMENT_AMOUNT
        );

        arrangeLocalProfile(admin);
        arrangePayment();
        arrangeBooking(booking);
        arrangePaymentSave();

        Payment result =
                paymentService.simulatePaymentSuccessForLoggedInUser(
                        PAYMENT_ID,
                        ADMIN_EMAIL
                );

        assertEquals("SUCCESS", result.getPaymentStatus());
        assertNotNull(result.getPaidAt());

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);
        verify(paymentRepository).save(payment);
    }

    @Test
    void shouldNotProcessAlreadySuccessfulPaymentAgain() {

        payment.setPaymentStatus("SUCCESS");

        arrangeLocalProfile(admin);
        arrangePayment();

        Payment result =
                paymentService.simulatePaymentSuccessForLoggedInUser(
                        PAYMENT_ID,
                        ADMIN_EMAIL
                );

        assertSame(payment, result);
        assertEquals("SUCCESS", result.getPaymentStatus());

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));

        verify(bookingRepository, never())
                .findById(BOOKING_ID);
    }

    @Test
    void shouldRejectPaymentSimulationForCancelledBooking() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                CUSTOMER_ID,
                "CANCELLED",
                PAYMENT_AMOUNT
        );

        arrangeLocalProfile(customer);
        arrangePayment();
        arrangeBooking(booking);

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.simulatePaymentSuccessForLoggedInUser(
                        PAYMENT_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void shouldRejectPaymentWhenAmountDoesNotMatchBooking() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                CUSTOMER_ID,
                "PENDING",
                new BigDecimal("2000.00")
        );

        arrangeLocalProfile(customer);
        arrangePayment();
        arrangeBooking(booking);

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.simulatePaymentSuccessForLoggedInUser(
                        PAYMENT_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void shouldRejectPaymentSimulationOutsideLocalProfile() {

        when(environment.acceptsProfiles(any(Profiles.class)))
                .thenReturn(false);

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.simulatePaymentSuccessForLoggedInUser(
                        PAYMENT_ID,
                        ADMIN_EMAIL
                )
        );

        verify(userRepository, never())
                .findByEmail(ADMIN_EMAIL);

        verify(paymentRepository, never())
                .findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void shouldRejectSimulationForFailedPayment() {

        payment.setPaymentStatus("FAILED");

        arrangeLocalProfile(admin);
        arrangePayment();

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.simulatePaymentSuccessForLoggedInUser(
                        PAYMENT_ID,
                        ADMIN_EMAIL
                )
        );

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    // ============================================================
    // REFUND PREPARATION TESTS
    // ============================================================

    @Test
    void customerCanPrepareRefundForOwnCancelledBooking() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                CUSTOMER_ID,
                "CANCELLED",
                PAYMENT_AMOUNT
        );

        payment.setPaymentStatus("SUCCESS");
        payment.setRefundStatus("NOT_REQUIRED");

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        arrangeBooking(booking);

        when(paymentRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(payment));

        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Payment result = paymentService.prepareRefundForCancelledBooking(
                BOOKING_ID,
                CUSTOMER_EMAIL
        );

        assertEquals("PENDING", result.getRefundStatus());
        assertEquals(PAYMENT_AMOUNT, result.getRefundAmount());
        assertNotNull(result.getRefundRequestedAt());

        assertNull(result.getRefundCompletedAt());
        assertNull(result.getRefundReference());

        verify(paymentRepository)
                .findByBookingIdForUpdate(BOOKING_ID);

        verify(paymentRepository).save(payment);
    }

    @Test
    void customerCannotRequestRefundForAnotherCustomersBooking() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                OTHER_CUSTOMER_ID,
                "CANCELLED",
                PAYMENT_AMOUNT
        );

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        arrangeBooking(booking);

        assertThrows(
                ForbiddenOperationException.class,
                () -> paymentService.prepareRefundForCancelledBooking(
                        BOOKING_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(paymentRepository, never())
                .findByBookingIdForUpdate(BOOKING_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void shouldRejectRefundForNonCancelledBooking() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                CUSTOMER_ID,
                "COMPLETED",
                PAYMENT_AMOUNT
        );

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        arrangeBooking(booking);

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.prepareRefundForCancelledBooking(
                        BOOKING_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(paymentRepository, never())
                .findByBookingIdForUpdate(BOOKING_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void shouldRejectRefundWhenPaymentDoesNotExist() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                CUSTOMER_ID,
                "CANCELLED",
                PAYMENT_AMOUNT
        );

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        arrangeBooking(booking);

        when(paymentRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.prepareRefundForCancelledBooking(
                        BOOKING_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(paymentRepository)
                .findByBookingIdForUpdate(BOOKING_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void shouldRejectRefundForUnsuccessfulPayment() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                CUSTOMER_ID,
                "CANCELLED",
                PAYMENT_AMOUNT
        );

        payment.setPaymentStatus("PENDING");
        payment.setRefundStatus("NOT_REQUIRED");

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        arrangeBooking(booking);

        when(paymentRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(payment));

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.prepareRefundForCancelledBooking(
                        BOOKING_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(paymentRepository)
                .findByBookingIdForUpdate(BOOKING_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void shouldRejectDuplicateRefundRequest() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                CUSTOMER_ID,
                "CANCELLED",
                PAYMENT_AMOUNT
        );

        payment.setPaymentStatus("SUCCESS");
        payment.setRefundStatus("PENDING");

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        arrangeBooking(booking);

        when(paymentRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(payment));

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.prepareRefundForCancelledBooking(
                        BOOKING_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(paymentRepository)
                .findByBookingIdForUpdate(BOOKING_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void shouldRejectRefundForInvalidPaymentAmount() {

        User customer = createUser(
                CUSTOMER_ID,
                CUSTOMER_EMAIL,
                "CUSTOMER"
        );

        Booking booking = createBooking(
                CUSTOMER_ID,
                "CANCELLED",
                PAYMENT_AMOUNT
        );

        payment.setPaymentStatus("SUCCESS");
        payment.setRefundStatus("NOT_REQUIRED");
        payment.setAmount(BigDecimal.ZERO);

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        arrangeBooking(booking);

        when(paymentRepository.findByBookingIdForUpdate(BOOKING_ID))
                .thenReturn(Optional.of(payment));

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.prepareRefundForCancelledBooking(
                        BOOKING_ID,
                        CUSTOMER_EMAIL
                )
        );

        verify(paymentRepository)
                .findByBookingIdForUpdate(BOOKING_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    // ============================================================
    // AUTHORIZED PAYMENT STATUS UPDATE TESTS
    // ============================================================

    @ParameterizedTest
    @CsvSource({
            "101, customer@test.com, CUSTOMER",
            "102, cleaner@test.com, CLEANER"
    })
    void nonAdminCannotUpdatePaymentStatusBeforePaymentLookup(
            Long userId,
            String email,
            String role) {

        User user = createUser(userId, email, role);

        when(userRepository.findByEmail(email))
                .thenReturn(Optional.of(user));

        PaymentStatusRequest request = new PaymentStatusRequest();
        request.setPaymentStatus("FAILED");

        assertThrows(
                ForbiddenOperationException.class,
                () -> paymentService.updatePaymentStatusForLoggedInUser(
                        PAYMENT_ID,
                        request,
                        email
                )
        );

        verify(paymentRepository, never())
                .findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void adminCanMarkPendingPaymentAsFailed() {

        when(userRepository.findByEmail(ADMIN_EMAIL))
                .thenReturn(Optional.of(admin));

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        payment.setPaidAt(LocalDateTime.now());

        arrangePaymentSave();

        PaymentStatusRequest request = new PaymentStatusRequest();
        request.setPaymentStatus("FAILED");

        Payment result =
                paymentService.updatePaymentStatusForLoggedInUser(
                        PAYMENT_ID,
                        request,
                        ADMIN_EMAIL
                );

        assertSame(payment, result);
        assertEquals("FAILED", result.getPaymentStatus());
        assertNull(result.getPaidAt());

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);
        verify(paymentRepository).save(payment);
    }

    @Test
    void adminCannotManuallyMarkPaymentAsSuccessful() {

        when(userRepository.findByEmail(ADMIN_EMAIL))
                .thenReturn(Optional.of(admin));

        PaymentStatusRequest request = new PaymentStatusRequest();
        request.setPaymentStatus("SUCCESS");

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.updatePaymentStatusForLoggedInUser(
                        PAYMENT_ID,
                        request,
                        ADMIN_EMAIL
                )
        );

        verify(paymentRepository, never())
                .findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }

    @Test
    void adminCannotChangeSuccessfulPaymentToFailed() {

        when(userRepository.findByEmail(ADMIN_EMAIL))
                .thenReturn(Optional.of(admin));

        payment.setPaymentStatus("SUCCESS");

        when(paymentRepository.findByIdForUpdate(PAYMENT_ID))
                .thenReturn(Optional.of(payment));

        PaymentStatusRequest request = new PaymentStatusRequest();
        request.setPaymentStatus("FAILED");

        assertThrows(
                ResourceNotFoundException.class,
                () -> paymentService.updatePaymentStatusForLoggedInUser(
                        PAYMENT_ID,
                        request,
                        ADMIN_EMAIL
                )
        );

        verify(paymentRepository).findByIdForUpdate(PAYMENT_ID);

        verify(paymentRepository, never())
                .save(any(Payment.class));
    }
}
