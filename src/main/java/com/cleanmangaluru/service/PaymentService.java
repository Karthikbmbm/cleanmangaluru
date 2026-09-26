package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.PaymentRequest;
import com.cleanmangaluru.dto.PaymentStatusRequest;
import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.Payment;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.exception.ResourceNotFoundException;
import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.PaymentRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;

    public PaymentService(
            PaymentRepository paymentRepository,
            BookingRepository bookingRepository,
            UserRepository userRepository) {

        this.paymentRepository = paymentRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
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

            throw new ResourceNotFoundException(
                    "Booking does not exist");
        }

        return paymentRepository.findByBookingId(bookingId);
    }

    public Payment createPayment(PaymentRequest request) {

        Booking booking = bookingRepository.findById(
                request.getBookingId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        // Prevent duplicate payment
        if (paymentRepository.existsByBookingId(
                request.getBookingId())) {

            throw new ResourceNotFoundException(
                    "Payment already exists for this booking");
        }

        // Payment amount must match booking price
        if (request.getAmount().compareTo(
                booking.getServicePrice()) != 0) {

            throw new ResourceNotFoundException(
                    "Payment amount must match the booking service price");
        }

        Payment payment = new Payment();

        payment.setBookingId(request.getBookingId());
        payment.setAmount(request.getAmount());
        payment.setPaymentMethod(request.getPaymentMethod());
        payment.setPaymentStatus("PENDING");

        payment.setTransactionReference(
                request.getTransactionReference());

        payment.setPaidAt(null);

        return paymentRepository.save(payment);
    }

    public Payment updatePaymentStatus(
            Long paymentId,
            PaymentStatusRequest request) {

        Payment payment = paymentRepository.findById(
                paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment does not exist"));

        payment.setPaymentStatus(
                request.getPaymentStatus());

        if ("SUCCESS".equals(
                request.getPaymentStatus())) {

            payment.setPaidAt(LocalDateTime.now());

        } else {

            payment.setPaidAt(null);
        }

        return paymentRepository.save(payment);
    }

    // ============================================================
    // SECURE GET ALL PAYMENTS
    // ============================================================

    public List<Payment> getPaymentsForLoggedInUser(
            String email) {

        User user = getUserByEmail(email);

        // ADMIN can see all payments
        if ("ADMIN".equals(user.getRole())) {

            return paymentRepository.findAll();
        }

        // CUSTOMER gets payments belonging to their bookings
        if ("CUSTOMER".equals(user.getRole())) {

            return paymentRepository.findAll()
                    .stream()
                    .filter(payment ->
                            isPaymentOwnedByCustomer(
                                    payment,
                                    user.getUserId()))
                    .toList();
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access payments");
    }

    // ============================================================
    // SECURE GET PAYMENT BY ID
    // ============================================================

    public Payment getPaymentByIdForLoggedInUser(
            Long paymentId,
            String email) {

        User user = getUserByEmail(email);

        Payment payment = paymentRepository.findById(
                paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment does not exist"));

        // ADMIN
        if ("ADMIN".equals(user.getRole())) {

            return payment;
        }

        // CUSTOMER
        if ("CUSTOMER".equals(user.getRole())
                && isPaymentOwnedByCustomer(
                        payment,
                        user.getUserId())) {

            return payment;
        }

        throw new ResourceNotFoundException(
                "You can access only your own payments");
    }

    // ============================================================
    // SECURE GET PAYMENTS BY BOOKING
    // ============================================================

    public List<Payment> getPaymentsByBookingIdForLoggedInUser(
            Long bookingId,
            String email) {

        User user = getUserByEmail(email);

        Booking booking = bookingRepository.findById(
                bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        // ADMIN
        if ("ADMIN".equals(user.getRole())) {

            return paymentRepository.findByBookingId(
                    bookingId);
        }

        // CUSTOMER
        if ("CUSTOMER".equals(user.getRole())) {

            if (!booking.getCustomerId()
                    .equals(user.getUserId())) {

                throw new ResourceNotFoundException(
                        "You can access payments only for your own bookings");
            }

            return paymentRepository.findByBookingId(
                    bookingId);
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access payments");
    }

    // ============================================================
    // SECURE CREATE PAYMENT
    // ============================================================

    public Payment createPaymentForLoggedInUser(
            PaymentRequest request,
            String email) {

        User user = getUserByEmail(email);

        // Only CUSTOMER can create payments
        if (!"CUSTOMER".equals(user.getRole())) {

            throw new ResourceNotFoundException(
                    "Only customers can create payments");
        }

        Booking booking = bookingRepository.findById(
                request.getBookingId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        // Customer can pay only for their own booking
        if (!booking.getCustomerId()
                .equals(user.getUserId())) {

            throw new ResourceNotFoundException(
                    "You can create a payment only for your own booking");
        }

        return createPayment(request);
    }

    // ============================================================
    // SECURE UPDATE PAYMENT STATUS
    // ============================================================

    public Payment updatePaymentStatusForLoggedInUser(
            Long paymentId,
            PaymentStatusRequest request,
            String email) {

        User user = getUserByEmail(email);

        Payment payment = paymentRepository.findById(
                paymentId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Payment does not exist"));

        // ADMIN can update any payment
        if ("ADMIN".equals(user.getRole())) {

            return updatePaymentStatus(
                    paymentId,
                    request);
        }

        // CUSTOMER can update only their own payment
        if ("CUSTOMER".equals(user.getRole())) {

            if (!isPaymentOwnedByCustomer(
                    payment,
                    user.getUserId())) {

                throw new ResourceNotFoundException(
                        "You can update only your own payment");
            }

            return updatePaymentStatus(
                    paymentId,
                    request);
        }

        throw new ResourceNotFoundException(
                "You are not allowed to update payment status");
    }

    // ============================================================
    // HELPER — CHECK PAYMENT OWNERSHIP
    // ============================================================

    private boolean isPaymentOwnedByCustomer(
            Payment payment,
            Long customerId) {

        Booking booking = bookingRepository.findById(
                payment.getBookingId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking associated with payment does not exist"));

        return booking.getCustomerId()
                .equals(customerId);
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