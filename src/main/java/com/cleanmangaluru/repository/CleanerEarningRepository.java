package com.cleanmangaluru.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.cleanmangaluru.entity.CleanerEarning;

import jakarta.persistence.LockModeType;

public interface CleanerEarningRepository
        extends JpaRepository<CleanerEarning, Long> {

    List<CleanerEarning> findByCleanerId(Long cleanerId);

    Optional<CleanerEarning> findByBookingId(Long bookingId);

    Optional<CleanerEarning> findByPaymentId(Long paymentId);

    List<CleanerEarning> findByCleanerIdAndEarningStatus(
            Long cleanerId,
            String earningStatus);

    // ============================================================
    // OWNERSHIP-SCOPED EARNING LOOKUP
    // ============================================================

    Optional<CleanerEarning> findByEarningIdAndCleanerId(
            Long earningId,
            Long cleanerId);

    // ============================================================
    // LOCK EARNING DURING PAYOUT
    // ============================================================

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            SELECT e
            FROM CleanerEarning e
            WHERE e.earningId = :earningId
            """)
    Optional<CleanerEarning> findByIdForUpdate(
            @Param("earningId") Long earningId);

    // ============================================================
    // PAYOUT REFERENCE DUPLICATE CHECK
    // ============================================================

    boolean existsByPayoutReferenceAndEarningIdNot(
            String payoutReference,
            Long earningId);
}