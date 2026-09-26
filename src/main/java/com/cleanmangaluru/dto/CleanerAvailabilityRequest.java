package com.cleanmangaluru.dto;

import jakarta.validation.constraints.NotNull;

public class CleanerAvailabilityRequest {

    @NotNull(message = "Availability is required")
    private Boolean available;

    public CleanerAvailabilityRequest() {
    }

    public Boolean getAvailable() {
        return available;
    }

    public void setAvailable(Boolean available) {
        this.available = available;
    }
}