package com.cleanmangaluru.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class CleanerProfileRequest {

    @NotNull(message = "Experience years is required")
    @Min(value = 0, message = "Experience years cannot be negative")
    private Integer experienceYears;

    public CleanerProfileRequest() {
    }

    public Integer getExperienceYears() {
        return experienceYears;
    }

    public void setExperienceYears(Integer experienceYears) {
        this.experienceYears = experienceYears;
    }
}