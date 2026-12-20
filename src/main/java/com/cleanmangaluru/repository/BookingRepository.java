
package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.Booking;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface BookingRepository extends JpaRepository<Booking, Long> {

    // Find all bookings belonging to a customer.
    List<Booking> findByCustomerId(Long customerId);

    // Find all bookings assigned to a cleaner.
    List<Booking> findByCleanerId(Long cleanerId);

    // Find a cleaner's bookings on a particular date.
    List<Booking> findByCleanerIdAndBookingDate(
            Long cleanerId,
            LocalDate bookingDate
    );

    // Find a customer's bookings on a particular date.
    List<Booking> findByCustomerIdAndBookingDate(
            Long customerId,
            LocalDate bookingDate
    );

    // Find cleaner bookings excluding a particular status.
    List<Booking> findByCleanerIdAndBookingDateAndBookingStatusNot(
            Long cleanerId,
            LocalDate bookingDate,
            String bookingStatus
    );

    // Find bookings waiting for cleaner assignment.
    List<Booking> findByBookingStatusAndCleanerIdIsNull(
            String bookingStatus
    );

    // Find unassigned bookings ordered by date and time.
    List<Booking> findByBookingStatusAndCleanerIdIsNullOrderByBookingDateAscBookingTimeAsc(
            String bookingStatus
    );

    // Lock a booking row during admin cleaner assignment.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT b FROM Booking b WHERE b.bookingId = :bookingId")
    Optional<Booking> findByBookingIdForUpdate(
            @Param("bookingId") Long bookingId
    );
}
