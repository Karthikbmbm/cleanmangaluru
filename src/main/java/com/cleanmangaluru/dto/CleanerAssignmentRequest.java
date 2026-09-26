package com.cleanmangaluru.dto;

import jakarta.validation.constraints.NotNull;

public class CleanerAssignmentRequest {

    @NotNull(message = "Cleaner ID is required")
    private Long cleanerId;

    public CleanerAssignmentRequest() {
    }

    public Long getCleanerId() {
        return cleanerId;
    }

    public void setCleanerId(Long cleanerId) {
        this.cleanerId = cleanerId;
    }
}