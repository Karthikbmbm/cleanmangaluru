package com.cleanmangaluru.controller;

import com.cleanmangaluru.dto.PaymentRequest;
import com.cleanmangaluru.dto.PaymentStatusRequest;
import com.cleanmangaluru.entity.Payment;
import com.cleanmangaluru.service.PaymentService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    /**
     * Get payments visible to the logged-in user.
     */
    @GetMapping
    public List<Payment> getAllPayments(Authentication authentication) {
        return paymentService.getPaymentsForLoggedInUser(
                authentication.getName());
    }

    /**
     * Get a payment by ID, subject to the logged-in user's permissions.
     */
    @GetMapping("/{paymentId}")
    public Payment getPaymentById(
            @PathVariable Long paymentId,
            Authentication authentication) {
        return paymentService.getPaymentByIdForLoggedInUser(
                paymentId,
                authentication.getName());
    }

    /**
     * Get payments belonging to a booking, subject to ownership checks.
     */
    @GetMapping("/booking/{bookingId}")
    public List<Payment> getPaymentsByBookingId(
            @PathVariable Long bookingId,
            Authentication authentication) {
        return paymentService.getPaymentsByBookingIdForLoggedInUser(
                bookingId,
                authentication.getName());
    }

    /**
     * Create a payment record.
     */
    @PostMapping
    public Payment createPayment(
            @Valid @RequestBody PaymentRequest request,
            Authentication authentication) {
        return paymentService.createPaymentForLoggedInUser(
                request,
                authentication.getName());
    }

    /**
     * Update payment status.
     * SUCCESS must not be manually confirmed through this endpoint.
     */
    @PutMapping("/{paymentId}/status")
    public Payment updatePaymentStatus(
            @PathVariable Long paymentId,
            @Valid @RequestBody PaymentStatusRequest request,
            Authentication authentication) {
        return paymentService.updatePaymentStatusForLoggedInUser(
                paymentId,
                request,
                authentication.getName());
    }

    /**
     * Local testing only: simulate payment success.
     * This must remain disabled outside the local profile.
     */
    @PostMapping("/{paymentId}/simulate-success")
    public Payment simulatePaymentSuccess(
            @PathVariable Long paymentId,
            Authentication authentication) {
        return paymentService.simulatePaymentSuccessForLoggedInUser(
                paymentId,
                authentication.getName());
    }

    /**
     * Request refund tracking for a successfully paid, cancelled booking.
     * This records a refund request; it does not transfer money.
     */
    @PostMapping("/booking/{bookingId}/refund")
    public Payment prepareRefund(
            @PathVariable Long bookingId,
            Authentication authentication) {
        return paymentService.prepareRefundForCancelledBooking(
                bookingId,
                authentication.getName());
    }

    /**
     * Admin only: move a refund to PROCESSING or FAILED.
     * COMPLETED must only be recorded after verified gateway confirmation.
     */
    @PutMapping("/{paymentId}/refund-status")
    public Payment updateRefundStatus(
            @PathVariable Long paymentId,
            @RequestParam String status,
            Authentication authentication) {
        return paymentService.updateRefundTrackingStatus(
                paymentId,
                status,
                authentication.getName());
    }
}
