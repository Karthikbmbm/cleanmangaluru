package com.cleanmangaluru.controller;

import com.cleanmangaluru.dto.ComplaintRequest;
import com.cleanmangaluru.dto.ComplaintStatusRequest;
import com.cleanmangaluru.entity.Complaint;
import com.cleanmangaluru.service.ComplaintService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/complaints")
public class ComplaintController {

    private final ComplaintService complaintService;

    public ComplaintController(ComplaintService complaintService) {
        this.complaintService = complaintService;
    }

    // ============================================================
    // GET COMPLAINTS FOR LOGGED-IN USER
    // ============================================================

    @GetMapping
    public List<Complaint> getAllComplaints(
            Authentication authentication) {

        return complaintService.getComplaintsForLoggedInUser(
                authentication.getName());
    }

    // ============================================================
    // GET COMPLAINT BY ID
    // ============================================================

    @GetMapping("/{complaintId}")
    public Complaint getComplaintById(
            @PathVariable Long complaintId,
            Authentication authentication) {

        return complaintService.getComplaintByIdForLoggedInUser(
                complaintId,
                authentication.getName());
    }

    // ============================================================
    // GET COMPLAINTS BY BOOKING
    // ============================================================

    @GetMapping("/booking/{bookingId}")
    public List<Complaint> getComplaintsByBookingId(
            @PathVariable Long bookingId,
            Authentication authentication) {

        return complaintService
                .getComplaintsByBookingIdForLoggedInUser(
                        bookingId,
                        authentication.getName());
    }

    // ============================================================
    // GET COMPLAINTS BY CUSTOMER
    // ============================================================

    @GetMapping("/customer/{customerId}")
    public List<Complaint> getComplaintsByCustomerId(
            @PathVariable Long customerId,
            Authentication authentication) {

        return complaintService
                .getComplaintsByCustomerIdForLoggedInUser(
                        customerId,
                        authentication.getName());
    }

    // ============================================================
    // GET COMPLAINTS BY CLEANER
    // ============================================================

    @GetMapping("/cleaner/{cleanerId}")
    public List<Complaint> getComplaintsByCleanerId(
            @PathVariable Long cleanerId,
            Authentication authentication) {

        return complaintService
                .getComplaintsByCleanerIdForLoggedInUser(
                        cleanerId,
                        authentication.getName());
    }

    // ============================================================
    // CREATE COMPLAINT
    // ============================================================

    @PostMapping
    public Complaint createComplaint(
            @Valid @RequestBody ComplaintRequest request,
            Authentication authentication) {

        return complaintService.createComplaintForLoggedInUser(
                request,
                authentication.getName());
    }

    // ============================================================
    // UPDATE COMPLAINT STATUS
    // ============================================================

    @PutMapping("/{complaintId}/status")
    public Complaint updateComplaintStatus(
            @PathVariable Long complaintId,
            @Valid @RequestBody ComplaintStatusRequest request,
            Authentication authentication) {

        return complaintService
                .updateComplaintStatusForLoggedInUser(
                        complaintId,
                        request,
                        authentication.getName());
    }
}