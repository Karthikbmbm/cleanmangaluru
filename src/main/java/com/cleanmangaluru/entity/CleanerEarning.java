
package com.cleanmangaluru.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.hibernate.annotations.CreationTimestamp;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "cleaner_earnings")
public class CleanerEarning {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "earning_id")
    private Long earningId;

    @Column(name = "booking_id", nullable = false, unique = true)
    private Long bookingId;

    @Column(name = "cleaner_id", nullable = false)
    private Long cleanerId;

    @Column(name = "payment_id", nullable = false, unique = true)
    private Long paymentId;

    @Column(name = "total_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "platform_commission", nullable = false, precision = 10, scale = 2)
    private BigDecimal platformCommission;

    @Column(name = "cleaner_amount", nullable = false, precision = 10, scale = 2)
    private BigDecimal cleanerAmount;

    @Column(name = "earning_status", nullable = false, length = 30)
    private String earningStatus = "PENDING";

    @Column(name = "earned_at")
    private LocalDateTime earnedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    // ============================================================
    // PAYOUT TRACKING
    // ============================================================

    @Column(name = "payout_reference", unique = true, length = 100)
    private String payoutReference;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "paid_by_admin_id")
    private Long paidByAdminId;

    public CleanerEarning() {
    }

    // ============================================================
    // GETTERS AND SETTERS
    // ============================================================

    public Long getEarningId() {
        return earningId;
    }

    public void setEarningId(Long earningId) {
        this.earningId = earningId;
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public Long getCleanerId() {
        return cleanerId;
    }

    public void setCleanerId(Long cleanerId) {
        this.cleanerId = cleanerId;
    }

    public Long getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Long paymentId) {
        this.paymentId = paymentId;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public void setTotalAmount(BigDecimal totalAmount) {
        this.totalAmount = totalAmount;
    }

    public BigDecimal getPlatformCommission() {
        return platformCommission;
    }

    public void setPlatformCommission(BigDecimal platformCommission) {
        this.platformCommission = platformCommission;
    }

    public BigDecimal getCleanerAmount() {
        return cleanerAmount;
    }

    public void setCleanerAmount(BigDecimal cleanerAmount) {
        this.cleanerAmount = cleanerAmount;
    }

    public String getEarningStatus() {
        return earningStatus;
    }

    public void setEarningStatus(String earningStatus) {
        this.earningStatus = earningStatus;
    }

    public LocalDateTime getEarnedAt() {
        return earnedAt;
    }

    public void setEarnedAt(LocalDateTime earnedAt) {
        this.earnedAt = earnedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public String getPayoutReference() {
        return payoutReference;
    }

    public void setPayoutReference(String payoutReference) {
        this.payoutReference = payoutReference;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        this.paidAt = paidAt;
    }

    public Long getPaidByAdminId() {
        return paidByAdminId;
    }

    public void setPaidByAdminId(Long paidByAdminId) {
        this.paidByAdminId = paidByAdminId;
    }
}
