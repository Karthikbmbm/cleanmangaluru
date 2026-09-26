package com.cleanmangaluru.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ReviewRequest {

    @NotNull(message = "Booking ID is required")
    private Long bookingId;

    @NotNull(message = "Customer ID is required")
    private Long customerId;

    @NotNull(message = "Cleaner ID is required")
    private Long cleanerId;

    @NotNull(message = "Rating is required")
    @DecimalMin(
            value = "1.0",
            message = "Rating must be at least 1.0"
    )
    @DecimalMax(
            value = "5.0",
            message = "Rating cannot be greater than 5.0"
    )
    private BigDecimal rating;

    @Size(
            max = 1000,
            message = "Review text cannot exceed 1000 characters"
    )
    private String reviewText;

    public ReviewRequest() {
    }

    public Long getBookingId() {
        return bookingId;
    }

    public void setBookingId(Long bookingId) {
        this.bookingId = bookingId;
    }

    public Long getCustomerId() {
        return customerId;
    }

    public void setCustomerId(Long customerId) {
        this.customerId = customerId;
    }

    public Long getCleanerId() {
        return cleanerId;
    }

    public void setCleanerId(Long cleanerId) {
        this.cleanerId = cleanerId;
    }

    public BigDecimal getRating() {
        return rating;
    }

    public void setRating(BigDecimal rating) {
        this.rating = rating;
    }

    public String getReviewText() {
        return reviewText;
    }

    public void setReviewText(String reviewText) {
        this.reviewText = reviewText;
    }
}