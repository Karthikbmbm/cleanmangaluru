
package com.cleanmangaluru.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CleanerPayoutRequest {

    @NotBlank(message = "Payout reference is required")
    @Size(
        max = 100,
        message = "Payout reference cannot exceed 100 characters"
    )
    private String payoutReference;

    public CleanerPayoutRequest() {
    }

    public String getPayoutReference() {
        return payoutReference;
    }

    public void setPayoutReference(String payoutReference) {
        this.payoutReference = payoutReference;
    }
}
