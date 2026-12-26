package com.cleanmangaluru.repository;

import com.cleanmangaluru.entity.CleanerProfile;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface CleanerProfileRepository
        extends JpaRepository<CleanerProfile, Long> {

    // Find cleaner profile by user ID.
    Optional<CleanerProfile> findByUserId(Long userId);

    // Find a cleaner profile belonging to a specific user.
    // This query does not acquire a database write lock.
    Optional<CleanerProfile> findByCleanerIdAndUserId(
            Long cleanerId,
            Long userId
    );

    // Retrieve a cleaner profile only when it is verified.
    // Used for customer access.
    Optional<CleanerProfile> findByCleanerIdAndVerificationStatus(
            Long cleanerId,
            String verificationStatus
    );

    // Find cleaner profiles by verification status and availability.
    List<CleanerProfile> findByVerificationStatusAndAvailable(
            String verificationStatus,
            Boolean available
    );

    // Lock cleaner row during booking assignment.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
           SELECT cp FROM CleanerProfile cp
           WHERE cp.cleanerId = :cleanerId
           """)
    Optional<CleanerProfile> findByCleanerIdForUpdate(
            @Param("cleanerId") Long cleanerId
    );

    // Lock a cleaner profile only when the requested user owns it.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
           SELECT cp FROM CleanerProfile cp
           WHERE cp.cleanerId = :cleanerId
           AND cp.userId = :userId
           """)
    Optional<CleanerProfile> findByCleanerIdAndUserIdForUpdate(
            @Param("cleanerId") Long cleanerId,
            @Param("userId") Long userId
    );
}