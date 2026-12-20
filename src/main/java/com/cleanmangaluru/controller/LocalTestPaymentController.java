package com.cleanmangaluru.controller;

import com.cleanmangaluru.entity.Payment;
import com.cleanmangaluru.service.PaymentService;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@Profile("local")
public class LocalTestPaymentController {

    private final PaymentService paymentService;

    public LocalTestPaymentController(
            PaymentService paymentService) {

        this.paymentService = paymentService;
    }

    // Available only when the local Spring profile is active.
    @PutMapping("/{paymentId}/simulate-success")
    public Payment simulatePaymentSuccess(
            @PathVariable Long paymentId,
            Authentication authentication) {

        return paymentService.simulatePaymentSuccessForLoggedInUser(
                paymentId,
                authentication.getName());
    }
}