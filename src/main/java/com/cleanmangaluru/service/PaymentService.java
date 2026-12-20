
package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.PaymentRequest;
import com.cleanmangaluru.dto.PaymentStatusRequest;

import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.Payment;
import com.cleanmangaluru.entity.User;

import com.cleanmangaluru.exception.ForbiddenOperationException;
import com.cleanmangaluru.exception.ResourceNotFoundException;

import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.PaymentRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final CleanerEarningService cleanerEarningService;
    private final Environment environment;

    public PaymentService(
            PaymentRepository paymentRepository,
            BookingRepository bookingRepository,
            UserRepository userRepository,
            CleanerEarningService cleanerEarningService,
            Environment environment) {

        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.cleanerEarningService = cleanerEarningService;
        this.environment = environment;
    }

    // ============================================================
    // EXISTING METHODS
    // ============================================================

    public List<Payment> getAllPayments() {
        return paymentRepository.findAll();
    }

    public Optional<Payment> getPaymentById(Long paymentId) {
        return paymentRepository.findById(paymentId);
    }

    public List<Payment> getPaymentsByBookingId(Long bookingId) {

        if (!bookingRepository.existsById(bookingId)) {
            throw new ResourceNotFoundException("Booking does not exist");
        }

        return paymentRepository.findByBookingId(bookingId);
    }

    // ============================================================
    // CREATE PAYMENT
    // ============================================================

    @Transactional
    public Payment createPayment(PaymentRequest request) {

        Booking booking = bookingRepository.findById(request.getBookingId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Booking does not exist"));

        // Prevent duplicate payment records.
        if (paymentRepository.existsByBookingId(request.getBookingId())) {
            throw new IllegalStateException(
                    "Payment already exists for this booking");
        }

        // Validate payment amount.
        if (request.getAmount() == null
                || booking.getServicePrice() == null
                || request.getAmount().compareTo(booking.getServicePrice()) != 0) {

            throw new ResourceNotFoundException(
                    "Payment amount must match the booking service price");
        }

        // Validate payment method.
        String method = request.getPaymentMethod();

        if (method == null
                || (!"UPI".equals(method) && !"CASH".equals(method))) {

            throw new ResourceNotFoundException(
                    "Payment method must be UPI or CASH");
        }

        Payment payment = new Payment();

        payment.setBookingId(request.getBookingId());
        payment.setAmount(request.getAmount());
        payment.setPaymentMethod(method);
        payment.setPaymentStatus("PENDING");

        // Transaction reference is not accepted from the customer.
        // It will be populated only after trusted payment verification.
        payment.setPaidAt(null);

        return paymentRepository.save(payment);
    }

    // ============================================================
    // GENERAL PAYMENT STATUS UPDATE
    //
    // This public method intentionally allows only PENDING -> FAILED.
    // It cannot be used by controllers or other services to set SUCCESS.
    //
    // A real gateway verification method must be implemented before
    // accepting real payments.
    // ============================================================

    @Transactional
    public Payment updatePaymentStatus(
            Long paymentId,
            PaymentStatusRequest request) {

        if (request == null || request.getPaymentStatus() == null) {
            throw new ResourceNotFoundException("Payment status is required");
        }

        String requestedStatus = request.getPaymentStatus();

        if (!"FAILED".equals(requestedStatus)) {
            throw new ResourceNotFoundException(
                    "Payment success must be confirmed through an authorized verification flow");
        }

        // Lock the payment row before checking and changing its status.
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment does not exist"));

        if ("SUCCESS".equals(payment.getPaymentStatus())) {
            throw new ResourceNotFoundException(
                    "A successful payment cannot be changed to FAILED");
        }

        if (!"PENDING".equals(payment.getPaymentStatus())) {
            throw new ResourceNotFoundException(
                    "Only pending payments can be marked as FAILED");
        }

        payment.setPaymentStatus("FAILED");
        payment.setPaidAt(null);

        return paymentRepository.save(payment);
    }

    // ============================================================
    // LOCAL-ONLY SIMULATE PAYMENT SUCCESS
    //
    // This method checks the active Spring profile itself as well as
    // requiring a local-only controller. It is not a gateway integration.
    // ============================================================

    @Transactional
    public Payment simulatePaymentSuccessForLoggedInUser(
            Long paymentId,
            String email) {

        if (!environment.acceptsProfiles(Profiles.of("local"))) {
            throw new ResourceNotFoundException(
                    "Payment simulation is available only in the local environment");
        }

        User user = getUserByEmail(email);

        // Only customers and admins may use the local test operation.
        if (!"CUSTOMER".equals(user.getRole())
                && !"ADMIN".equals(user.getRole())) {

            throw new ForbiddenOperationException(
                    "You are not allowed to simulate payment success");
        }

        // Lock the payment row before checking its current status.
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment does not exist"));

        // Customers can simulate payment only for their own bookings.
        if ("CUSTOMER".equals(user.getRole())
                && !isPaymentOwnedByCustomer(payment, user.getUserId())) {

            throw new ForbiddenOperationException(
                    "You can access only your own payments");
        }

        // Do not process an already successful payment again.
        if ("SUCCESS".equals(payment.getPaymentStatus())) {
            return payment;
        }

        // Only pending payments can be simulated.
        if (!"PENDING".equals(payment.getPaymentStatus())) {
            throw new ResourceNotFoundException(
                    "Only pending payments can be simulated");
        }

        Booking booking = bookingRepository.findById(payment.getBookingId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Booking does not exist"));

        // Cancelled bookings must never accept a new simulated payment.
        if ("CANCELLED".equals(booking.getBookingStatus())) {
            throw new ResourceNotFoundException(
                    "Payment cannot be simulated for a cancelled booking");
        }

        // Verify the stored amount still matches the booking.
        if (payment.getAmount() == null
                || booking.getServicePrice() == null
                || payment.getAmount().compareTo(booking.getServicePrice()) != 0) {

            throw new ResourceNotFoundException(
                    "Payment amount does not match the booking service price");
        }

        // Use a private transition method so the public status-update method
        // can remain restricted to FAILED.
        return applyVerifiedPaymentSuccess(payment);
    }

    // ============================================================
    // INTERNAL SUCCESS TRANSITION
    //
    // Currently called only by the guarded local simulation method.
    // A real gateway callback must call this only after verifying
    // the provider's signature and transaction details.
    // ============================================================

    private Payment applyVerifiedPaymentSuccess(Payment payment) {

        if (!"PENDING".equals(payment.getPaymentStatus())) {
            throw new ResourceNotFoundException(
                    "Only pending payments can transition to SUCCESS");
        }

        payment.setPaymentStatus("SUCCESS");
        payment.setPaidAt(LocalDateTime.now());

        Payment savedPayment = paymentRepository.save(payment);

        createEarningIfEligible(savedPayment.getBookingId());

        return savedPayment;
    }

    // ============================================================
    // SECURE GET ALL PAYMENTS
    // ============================================================

    public List<Payment> getPaymentsForLoggedInUser(String email) {

        User user = getUserByEmail(email);

        // Admin can see all payments.
        if ("ADMIN".equals(user.getRole())) {
            return paymentRepository.findAll();
        }

        // Customer can see payments belonging to their bookings.
        if ("CUSTOMER".equals(user.getRole())) {
            return paymentRepository.findAll()
                    .stream()
                    .filter(payment ->
                            isPaymentOwnedByCustomer(payment, user.getUserId()))
                    .toList();
        }

        throw new ForbiddenOperationException(
                "You are not allowed to access payments");
    }

    // ============================================================
    // SECURE GET PAYMENT BY ID
    // ============================================================

    public Payment getPaymentByIdForLoggedInUser(
            Long paymentId,
            String email) {

        User user = getUserByEmail(email);

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment does not exist"));

        // Admin can access any payment.
        if ("ADMIN".equals(user.getRole())) {
            return payment;
        }

        // Customer can access their own payment.
        if ("CUSTOMER".equals(user.getRole())
                && isPaymentOwnedByCustomer(payment, user.getUserId())) {

            return payment;
        }

        throw new ForbiddenOperationException(
                "You can access only your own payments");
    }

    // ============================================================
    // SECURE GET PAYMENTS BY BOOKING
    // ============================================================

    public List<Payment> getPaymentsByBookingIdForLoggedInUser(
            Long bookingId,
            String email) {

        User user = getUserByEmail(email);

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Booking does not exist"));

        // Admin can access any booking's payments.
        if ("ADMIN".equals(user.getRole())) {
            return paymentRepository.findByBookingId(bookingId);
        }

        // Customer can access only their own booking's payments.
        if ("CUSTOMER".equals(user.getRole())) {

            if (!booking.getCustomerId().equals(user.getUserId())) {
                throw new ForbiddenOperationException(
                        "You can access payments only for your own bookings");
            }

            return paymentRepository.findByBookingId(bookingId);
        }

        throw new ForbiddenOperationException(
                "You are not allowed to access payments");
    }

    // ============================================================
    // SECURE CREATE PAYMENT
    // ============================================================

    @Transactional
    public Payment createPaymentForLoggedInUser(
            PaymentRequest request,
            String email) {

        User user = getUserByEmail(email);

        // Only customers can create payment records.
        if (!"CUSTOMER".equals(user.getRole())) {
            throw new ForbiddenOperationException(
                    "Only customers can create payments");
        }

        Booking booking = bookingRepository.findById(request.getBookingId())
                .orElseThrow(() ->
                        new ResourceNotFoundException("Booking does not exist"));

        // Customers can pay only for their own bookings.
        if (!booking.getCustomerId().equals(user.getUserId())) {
            throw new ForbiddenOperationException(
                    "You can create a payment only for your own booking");
        }

        return createPayment(request);
    }

    // ============================================================
    // SECURE UPDATE PAYMENT STATUS
    // ============================================================

    @Transactional
    public Payment updatePaymentStatusForLoggedInUser(
            Long paymentId,
            PaymentStatusRequest request,
            String email) {

        User user = getUserByEmail(email);

        // Lock the payment row before checking its status.
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment does not exist"));

        String requestedStatus = request.getPaymentStatus();

        // Customers cannot directly change payment status.
        if ("CUSTOMER".equals(user.getRole())) {

            if (!isPaymentOwnedByCustomer(payment, user.getUserId())) {
                throw new ForbiddenOperationException(
                        "You can update only your own payment");
            }

            throw new ForbiddenOperationException(
                    "Payment status must be confirmed by the payment system");
        }

        // Only administrators may use this exception endpoint.
        if (!"ADMIN".equals(user.getRole())) {
            throw new ForbiddenOperationException(
                    "You are not allowed to update payment status");
        }

        // Admins cannot manually declare a payment successful.
        if ("SUCCESS".equals(requestedStatus)) {
            throw new ResourceNotFoundException(
                    "Payment success must be confirmed by the payment gateway");
        }

        // Do not overwrite a successful payment with FAILED.
        if ("SUCCESS".equals(payment.getPaymentStatus())) {
            throw new ResourceNotFoundException(
                    "A successful payment cannot be changed to FAILED");
        }

        // Only pending payments can be marked FAILED here.
        if ("FAILED".equals(requestedStatus)
                && "PENDING".equals(payment.getPaymentStatus())) {

            return updatePaymentStatus(paymentId, request);
        }

        throw new ResourceNotFoundException(
                "Only pending payments can be marked as FAILED");
    }

    // ============================================================
    // CREATE CLEANER EARNING IF ELIGIBLE
    // ============================================================

    @Transactional
    public void createEarningIfEligible(Long bookingId) {

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Booking does not exist"));

        // Booking must be completed.
        if (!"COMPLETED".equals(booking.getBookingStatus())) {
            return;
        }

        // Booking must have an assigned cleaner.
        if (booking.getCleanerId() == null) {
            return;
        }

        List<Payment> payments = paymentRepository.findByBookingId(bookingId);

        if (payments.isEmpty()) {
            return;
        }

        Payment payment = payments.get(0);

        // Payment must be successful.
        if (!"SUCCESS".equals(payment.getPaymentStatus())) {
            return;
        }

        // Prevent duplicate cleaner earnings.
        boolean earningAlreadyExists =
                cleanerEarningService
                        .getEarningsByCleaner(booking.getCleanerId())
                        .stream()
                        .anyMatch(earning ->
                                booking.getBookingId().equals(
                                        earning.getBookingId()));

        if (earningAlreadyExists) {
            return;
        }

        // Create cleaner earning.
        cleanerEarningService.createEarning(
                booking.getBookingId(),
                booking.getCleanerId(),
                payment.getPaymentId(),
                payment.getAmount());
    }

    // ============================================================
    // PREPARE REFUND FOR A CANCELLED BOOKING
    // Records a refund request only; does not transfer money.
    // ============================================================

    @Transactional
    public Payment prepareRefundForCancelledBooking(
            Long bookingId,
            String email) {

        User user = getUserByEmail(email);

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Booking does not exist"));

        if (!"ADMIN".equals(user.getRole())
                && !"CUSTOMER".equals(user.getRole())) {

            throw new ForbiddenOperationException(
                    "You are not allowed to request a refund");
        }

        if ("CUSTOMER".equals(user.getRole())
                && !booking.getCustomerId().equals(user.getUserId())) {

            throw new ForbiddenOperationException(
                    "You can request a refund only for your own booking");
        }

        if (!"CANCELLED".equals(booking.getBookingStatus())) {
            throw new ResourceNotFoundException(
                    "A refund can be requested only for a cancelled booking");
        }

        // Lock the payment row so simultaneous refund requests cannot
        // both pass the NOT_REQUIRED status check.
        Payment payment = paymentRepository.findByBookingIdForUpdate(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "No payment exists for this booking"));

        if (!"SUCCESS".equals(payment.getPaymentStatus())) {
            throw new ResourceNotFoundException(
                    "Only successful payments can be considered for a refund");
        }

        if (!"NOT_REQUIRED".equals(payment.getRefundStatus())) {
            throw new ResourceNotFoundException(
                    "A refund request already exists or has been processed");
        }

        if (payment.getAmount() == null
                || payment.getAmount().compareTo(java.math.BigDecimal.ZERO) <= 0) {

            throw new ResourceNotFoundException(
                    "Payment amount is invalid for a refund");
        }

        payment.setRefundStatus("PENDING");
        payment.setRefundAmount(payment.getAmount());
        payment.setRefundRequestedAt(LocalDateTime.now());
        payment.setRefundCompletedAt(null);
        payment.setRefundReference(null);

        return paymentRepository.save(payment);
    }

    // ============================================================
    // UPDATE REFUND TRACKING STATUS
    // COMPLETED is intentionally excluded until verified gateway confirmation.
    // ============================================================

    @Transactional
    public Payment updateRefundTrackingStatus(
            Long paymentId,
            String refundStatus,
            String email) {

        User user = getUserByEmail(email);

        if (!"ADMIN".equals(user.getRole())) {
            throw new ForbiddenOperationException(
                    "Only administrators can update refund tracking");
        }

        // Lock the payment row before validating the refund transition.
        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException("Payment does not exist"));

        if (!"PROCESSING".equals(refundStatus)
                && !"FAILED".equals(refundStatus)) {

            throw new ResourceNotFoundException(
                    "Refund status must be PROCESSING or FAILED");
        }

        String currentStatus = payment.getRefundStatus();

        boolean validTransition =
                ("PENDING".equals(currentStatus)
                        && ("PROCESSING".equals(refundStatus)
                            || "FAILED".equals(refundStatus)))
                || ("PROCESSING".equals(currentStatus)
                        && "FAILED".equals(refundStatus))
                || ("FAILED".equals(currentStatus)
                        && "PROCESSING".equals(refundStatus));

        if (!validTransition) {
            throw new ResourceNotFoundException(
                    "Invalid refund status transition from "
                            + currentStatus + " to " + refundStatus);
        }

        payment.setRefundStatus(refundStatus);

        return paymentRepository.save(payment);
    }

    // ============================================================
    // HELPER — CHECK PAYMENT OWNERSHIP
    // ============================================================

    private boolean isPaymentOwnedByCustomer(
            Payment payment,
            Long customerId) {

        Booking booking = bookingRepository.findById(payment.getBookingId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking associated with payment does not exist"));

        return booking.getCustomerId().equals(customerId);
    }

    // ============================================================
    // HELPER — GET USER FROM JWT
    // ============================================================

    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Logged-in user does not exist"));
    }
}
