package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.Booking;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByCustomerId(Long customerId);

    List<Booking> findByCleanerId(Long cleanerId);
}