package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.Payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findByBookingId(Long bookingId);

    boolean existsByBookingId(Long bookingId);
}