package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.Complaint;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ComplaintRepository extends JpaRepository<Complaint, Long> {

    List<Complaint> findByBookingId(Long bookingId);

    List<Complaint> findByCustomerId(Long customerId);

    List<Complaint> findByCleanerId(Long cleanerId);
}