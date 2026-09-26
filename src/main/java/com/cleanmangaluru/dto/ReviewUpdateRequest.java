package com.cleanmangaluru.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class ReviewUpdateRequest {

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

    public ReviewUpdateRequest() {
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