package com.cleanmangaluru.controller;

import com.cleanmangaluru.dto.PaymentRequest;
import com.cleanmangaluru.dto.PaymentStatusRequest;
import com.cleanmangaluru.entity.Payment;
import com.cleanmangaluru.service.PaymentService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    // ============================================================
    // GET PAYMENTS FOR LOGGED-IN USER
    // ============================================================

    @GetMapping
    public List<Payment> getAllPayments(
            Authentication authentication) {

        return paymentService.getPaymentsForLoggedInUser(
                authentication.getName());
    }

    // ============================================================
    // GET PAYMENT BY ID
    // ============================================================

    @GetMapping("/{paymentId}")
    public Payment getPaymentById(
            @PathVariable Long paymentId,
            Authentication authentication) {

        return paymentService.getPaymentByIdForLoggedInUser(
                paymentId,
                authentication.getName());
    }

    // ============================================================
    // GET PAYMENTS BY BOOKING
    // ============================================================

    @GetMapping("/booking/{bookingId}")
    public List<Payment> getPaymentsByBookingId(
            @PathVariable Long bookingId,
            Authentication authentication) {

        return paymentService
                .getPaymentsByBookingIdForLoggedInUser(
                        bookingId,
                        authentication.getName());
    }

    // ============================================================
    // CREATE PAYMENT
    // ============================================================

    @PostMapping
    public Payment createPayment(
            @Valid @RequestBody PaymentRequest request,
            Authentication authentication) {

        return paymentService.createPaymentForLoggedInUser(
                request,
                authentication.getName());
    }

    // ============================================================
    // UPDATE PAYMENT STATUS
    // ============================================================

    @PutMapping("/{paymentId}/status")
    public Payment updatePaymentStatus(
            @PathVariable Long paymentId,
            @Valid @RequestBody PaymentStatusRequest request,
            Authentication authentication) {

        return paymentService
                .updatePaymentStatusForLoggedInUser(
                        paymentId,
                        request,
                        authentication.getName());
    }
}