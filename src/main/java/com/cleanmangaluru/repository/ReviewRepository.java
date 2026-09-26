package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.Review;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Long> {

    Optional<Review> findByBookingId(Long bookingId);

    List<Review> findByCustomerId(Long customerId);

    List<Review> findByCleanerId(Long cleanerId);
}