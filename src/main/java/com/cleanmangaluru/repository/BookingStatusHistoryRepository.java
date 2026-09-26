package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.BookingStatusHistory;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BookingStatusHistoryRepository
        extends JpaRepository<BookingStatusHistory, Long> {

    List<BookingStatusHistory> findByBookingId(Long bookingId);

}