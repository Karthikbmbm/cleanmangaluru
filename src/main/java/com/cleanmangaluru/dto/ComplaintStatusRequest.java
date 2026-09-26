package com.cleanmangaluru.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class ComplaintStatusRequest {

    @NotBlank(message = "Complaint status is required")
    @Pattern(
        regexp = "IN_PROGRESS|RESOLVED|REJECTED",
        message = "Status must be IN_PROGRESS, RESOLVED, or REJECTED"
    )
    private String complaintStatus;

    @Size(max = 1000, message = "Resolution notes cannot exceed 1000 characters")
    private String resolutionNotes;

    public ComplaintStatusRequest() {
    }

    public String getComplaintStatus() {
        return complaintStatus;
    }

    public void setComplaintStatus(String complaintStatus) {
        this.complaintStatus = complaintStatus;
    }

    public String getResolutionNotes() {
        return resolutionNotes;
    }

    public void setResolutionNotes(String resolutionNotes) {
        this.resolutionNotes = resolutionNotes;
    }
}