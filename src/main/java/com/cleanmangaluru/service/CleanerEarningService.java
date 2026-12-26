package com.cleanmangaluru.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.CleanerEarning;
import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.Payment;

import com.cleanmangaluru.exception.ResourceNotFoundException;

import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.CleanerEarningRepository;
import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.PaymentRepository;

@Service
public class CleanerEarningService {

    private static final BigDecimal PLATFORM_COMMISSION_RATE =
            new BigDecimal("0.20");

    private final CleanerEarningRepository cleanerEarningRepository;
    private final CleanerProfileRepository cleanerProfileRepository;
    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;

    public CleanerEarningService(
            CleanerEarningRepository cleanerEarningRepository,
            CleanerProfileRepository cleanerProfileRepository,
            PaymentRepository paymentRepository,
            BookingRepository bookingRepository) {

        this.cleanerEarningRepository = cleanerEarningRepository;
        this.cleanerProfileRepository = cleanerProfileRepository;
        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
    }

    // ============================================================
    // CREATE CLEANER EARNING
    // ============================================================

    @Transactional
    public CleanerEarning createEarning(
            Long bookingId,
            Long cleanerId,
            Long paymentId,
            BigDecimal totalAmount) {

        // Validate required IDs.

        if (bookingId == null || cleanerId == null || paymentId == null) {
            throw new IllegalStateException(
                    "Booking, cleaner and payment IDs are required");
        }

        // Validate earning amount.

        if (totalAmount == null
                || totalAmount.compareTo(BigDecimal.ZERO) <= 0) {

            throw new IllegalStateException(
                    "Earning amount must be positive");
        }

        // Verify booking exists.

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        // Booking must be completed.

        if (!"COMPLETED".equalsIgnoreCase(
                booking.getBookingStatus())) {

            throw new IllegalStateException(
                    "Cleaner earnings can only be created for completed bookings");
        }

        // Verify assigned cleaner.

        if (!Objects.equals(booking.getCleanerId(), cleanerId)) {

            throw new IllegalStateException(
                    "Cleaner does not match the assigned booking cleaner");
        }

        // Verify earning amount against booking service price.

        if (booking.getServicePrice() == null
                || booking.getServicePrice().compareTo(totalAmount) != 0) {

            throw new IllegalStateException(
                    "Earning amount does not match booking service price");
        }

        // Verify payment exists.

        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment does not exist"));

        // Payment must be successful.

        if (!"SUCCESS".equalsIgnoreCase(payment.getPaymentStatus())) {

            throw new IllegalStateException(
                    "Cleaner earnings require a successful payment");
        }

        // Payment must belong to the supplied booking.

        if (!Objects.equals(payment.getBookingId(), bookingId)) {

            throw new IllegalStateException(
                    "Payment does not belong to this booking");
        }

        // Payment amount must match the earning amount.

        if (payment.getAmount() == null
                || payment.getAmount().compareTo(totalAmount) != 0) {

            throw new IllegalStateException(
                    "Earning amount does not match the verified payment");
        }

        // Prevent duplicate earnings for the same booking.

        Optional<CleanerEarning> existing =
                cleanerEarningRepository.findByBookingId(bookingId);

        if (existing.isPresent()) {

            CleanerEarning existingEarning = existing.get();

            // Return the existing earning for an identical retry.

            if (Objects.equals(existingEarning.getPaymentId(), paymentId)
                    && Objects.equals(existingEarning.getCleanerId(), cleanerId)
                    && existingEarning.getTotalAmount() != null
                    && existingEarning.getTotalAmount()
                            .compareTo(totalAmount) == 0) {

                return existingEarning;
            }

            throw new IllegalStateException(
                    "A different earning already exists for this booking");
        }

        // Calculate 20% platform commission.

        BigDecimal platformCommission =
                totalAmount
                        .multiply(PLATFORM_COMMISSION_RATE)
                        .setScale(2, RoundingMode.HALF_UP);

        // Calculate 80% cleaner amount.

        BigDecimal cleanerAmount =
                totalAmount
                        .subtract(platformCommission)
                        .setScale(2, RoundingMode.HALF_UP);

        CleanerEarning earning = new CleanerEarning();

        earning.setBookingId(bookingId);
        earning.setCleanerId(cleanerId);
        earning.setPaymentId(paymentId);

        earning.setTotalAmount(totalAmount);
        earning.setPlatformCommission(platformCommission);
        earning.setCleanerAmount(cleanerAmount);

        earning.setEarningStatus("PENDING");
        earning.setEarnedAt(LocalDateTime.now());

        return cleanerEarningRepository.save(earning);
    }

    // ============================================================
    // GET EARNINGS BY CLEANER
    // ============================================================

    @Transactional(readOnly = true)
    public List<CleanerEarning> getEarningsByCleaner(Long cleanerId) {

        return cleanerEarningRepository.findByCleanerId(cleanerId);
    }

    // ============================================================
    // GET PENDING EARNINGS BY CLEANER
    // ============================================================

    @Transactional(readOnly = true)
    public List<CleanerEarning> getPendingEarningsByCleaner(
            Long cleanerId) {

        return cleanerEarningRepository
                .findByCleanerIdAndEarningStatus(
                        cleanerId,
                        "PENDING");
    }

    // ============================================================
    // GET EARNING BY ID
    // ADMIN LOOKUP
    // ============================================================

    @Transactional(readOnly = true)
    public CleanerEarning getEarningById(Long earningId) {

        return cleanerEarningRepository.findById(earningId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Cleaner earning does not exist"));
    }

    // ============================================================
    // GET EARNING BY ID AND CLEANER ID
    // OWNERSHIP-SCOPED LOOKUP
    // ============================================================

    @Transactional(readOnly = true)
    public CleanerEarning getEarningByIdForCleaner(
            Long earningId,
            Long cleanerId) {

        return cleanerEarningRepository
                .findByEarningIdAndCleanerId(
                        earningId,
                        cleanerId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Cleaner earning does not exist"));
    }

    // ============================================================
    // GET CLEANER ID BY USER ID
    // ============================================================

    @Transactional(readOnly = true)
    public Long getCleanerIdByUserId(Long userId) {

        CleanerProfile cleanerProfile =
                cleanerProfileRepository.findByUserId(userId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"));

        return cleanerProfile.getCleanerId();
    }

    // ============================================================
    // MARK CLEANER EARNING AS PAID
    // ADMIN ONLY - CONTROLLER ENFORCES ADMIN ROLE
    // ============================================================

    @Transactional
    public CleanerEarning markEarningAsPaid(
            Long earningId,
            String payoutReference,
            Long adminUserId) {

        // Validate administrator ID.

        if (adminUserId == null || adminUserId <= 0) {

            throw new IllegalStateException(
                    "Valid administrator ID is required");
        }

        // Validate payout reference.

        if (payoutReference == null || payoutReference.isBlank()) {

            throw new IllegalStateException(
                    "Payout reference is required");
        }

        String reference = payoutReference.trim();

        if (reference.length() > 100) {

            throw new IllegalStateException(
                    "Payout reference cannot exceed 100 characters");
        }

        // Lock earning row to prevent simultaneous payout updates.

        CleanerEarning earning =
                cleanerEarningRepository.findByIdForUpdate(earningId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner earning does not exist"));

        // Lock and verify associated payment.

        Payment payment =
                paymentRepository.findByIdForUpdate(earning.getPaymentId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Associated payment does not exist"));

        // Payment must be successful.

        if (!"SUCCESS".equalsIgnoreCase(payment.getPaymentStatus())) {

            throw new IllegalStateException(
                    "Only successfully paid bookings are eligible for cleaner payout");
        }

        // Verify payment and earning belong to the same booking.

        if (!Objects.equals(payment.getBookingId(), earning.getBookingId())) {

            throw new IllegalStateException(
                    "Payment and earning booking IDs do not match");
        }

        // Verify payment amount.

        if (payment.getAmount() == null
                || earning.getTotalAmount() == null
                || payment.getAmount().compareTo(
                        earning.getTotalAmount()) != 0) {

            throw new IllegalStateException(
                    "Payment amount does not match the cleaner earning");
        }

        // Block payout while a refund is unresolved.

        String refundStatus = normalizeStatus(payment.getRefundStatus());

        if (!"NOT_REQUIRED".equals(refundStatus)) {

            throw new IllegalStateException(
                    "Cleaner payout is blocked because this payment has refund activity");
        }

        // Check current earning status.

        String currentStatus =
                normalizeStatus(earning.getEarningStatus());

        // Repeated request with the same reference is idempotent.

        if ("PAID".equals(currentStatus)) {

            if (reference.equals(earning.getPayoutReference())) {
                return earning;
            }

            throw new IllegalStateException(
                    "This earning has already been paid with another reference");
        }

        // Only pending earnings can be paid.

        if (!"PENDING".equals(currentStatus)) {

            throw new IllegalStateException(
                    "Only pending earnings can be paid");
        }

        // Prevent reuse of payout transaction reference.

        if (cleanerEarningRepository
                .existsByPayoutReferenceAndEarningIdNot(
                        reference,
                        earningId)) {

            throw new IllegalStateException(
                    "This payout reference has already been used");
        }

        // Record payout.
        // Actual bank / UPI transfer must be performed separately.

        earning.setPayoutReference(reference);
        earning.setPaidAt(LocalDateTime.now());
        earning.setPaidByAdminId(adminUserId);
        earning.setEarningStatus("PAID");

        return cleanerEarningRepository.save(earning);
    }

    // ============================================================
    // STATUS NORMALIZATION
    // ============================================================

    private String normalizeStatus(String status) {

        return status == null
                ? ""
                : status.trim().toUpperCase(Locale.ROOT);
    }
}