package com.cleanmangaluru.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class CleanerVerificationRequest {

    @NotBlank(message = "Verification status is required")
    @Pattern(
            regexp = "VERIFIED|REJECTED",
            message = "Verification status must be VERIFIED or REJECTED"
    )
    private String verificationStatus;

    public CleanerVerificationRequest() {
    }

    public String getVerificationStatus() {
        return verificationStatus;
    }

    public void setVerificationStatus(String verificationStatus) {
        this.verificationStatus = verificationStatus;
    }
}