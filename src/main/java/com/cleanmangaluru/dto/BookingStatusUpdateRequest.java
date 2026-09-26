package com.cleanmangaluru.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class BookingStatusUpdateRequest {

    @NotBlank(message = "Booking status is required")
    @Pattern(
            regexp = "ACCEPTED|IN_PROGRESS|COMPLETED",
            message = "Status must be ACCEPTED, IN_PROGRESS, or COMPLETED"
    )
    private String bookingStatus;

    public BookingStatusUpdateRequest() {
    }

    public String getBookingStatus() {
        return bookingStatus;
    }

    public void setBookingStatus(String bookingStatus) {
        this.bookingStatus = bookingStatus;
    }
}