package com.cleanmangaluru.controller;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import com.cleanmangaluru.dto.CleanerPayoutRequest;
import com.cleanmangaluru.entity.CleanerEarning;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.exception.ForbiddenOperationException;
import com.cleanmangaluru.exception.ResourceNotFoundException;
import com.cleanmangaluru.repository.UserRepository;
import com.cleanmangaluru.service.CleanerEarningService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/cleaner-earnings")
public class CleanerEarningController {

    private final CleanerEarningService cleanerEarningService;
    private final UserRepository userRepository;

    public CleanerEarningController(
            CleanerEarningService cleanerEarningService,
            UserRepository userRepository) {

        this.cleanerEarningService = cleanerEarningService;
        this.userRepository = userRepository;
    }

    // ============================================================
    // GET MY EARNINGS
    // ============================================================

    @GetMapping("/my")
    public ResponseEntity<List<CleanerEarning>> getMyEarnings(
            Authentication authentication) {

        User user = getLoggedInUser(authentication.getName());

        if (!"CLEANER".equals(user.getRole())) {
            throw new ForbiddenOperationException(
                    "Only cleaners can access earnings");
        }

        Long cleanerId =
                cleanerEarningService.getCleanerIdByUserId(
                        user.getUserId());

        return ResponseEntity.ok(
                cleanerEarningService.getEarningsByCleaner(cleanerId));
    }

    // ============================================================
    // GET MY PENDING EARNINGS
    // ============================================================

    @GetMapping("/my/pending")
    public ResponseEntity<List<CleanerEarning>> getMyPendingEarnings(
            Authentication authentication) {

        User user = getLoggedInUser(authentication.getName());

        if (!"CLEANER".equals(user.getRole())) {
            throw new ForbiddenOperationException(
                    "Only cleaners can access earnings");
        }

        Long cleanerId =
                cleanerEarningService.getCleanerIdByUserId(
                        user.getUserId());

        return ResponseEntity.ok(
                cleanerEarningService.getPendingEarningsByCleaner(cleanerId));
    }

    // ============================================================
    // GET EARNINGS BY CLEANER ID
    // ADMIN ONLY
    // ============================================================

    @GetMapping("/cleaner/{cleanerId}")
    public ResponseEntity<List<CleanerEarning>> getEarningsByCleaner(
            @PathVariable Long cleanerId,
            Authentication authentication) {

        User user = getLoggedInUser(authentication.getName());

        if (!"ADMIN".equals(user.getRole())) {
            throw new ForbiddenOperationException(
                    "Only admins can access another cleaner's earnings");
        }

        return ResponseEntity.ok(
                cleanerEarningService.getEarningsByCleaner(cleanerId));
    }

    // ============================================================
    // GET SINGLE EARNING
    // ADMIN: ANY EARNING
    // CLEANER: OWN EARNINGS ONLY
    // ============================================================

    @GetMapping("/{earningId}")
    public ResponseEntity<CleanerEarning> getEarningById(
            @PathVariable Long earningId,
            Authentication authentication) {

        User user = getLoggedInUser(authentication.getName());

        // ADMIN can access any earning.

        if ("ADMIN".equals(user.getRole())) {

            CleanerEarning earning =
                    cleanerEarningService.getEarningById(earningId);

            return ResponseEntity.ok(earning);
        }

        // Reject unsupported roles before retrieving earning data.

        if (!"CLEANER".equals(user.getRole())) {
            throw new ForbiddenOperationException(
                    "You are not allowed to access earnings");
        }

        // Resolve cleaner ID using authenticated user identity.

        Long cleanerId =
                cleanerEarningService.getCleanerIdByUserId(
                        user.getUserId());

        // Retrieve only an earning belonging to this cleaner.

        CleanerEarning earning =
                cleanerEarningService.getEarningByIdForCleaner(
                        earningId,
                        cleanerId);

        return ResponseEntity.ok(earning);
    }

    // ============================================================
    // MARK EARNING AS PAID
    // ADMIN ONLY
    // ============================================================

    @PutMapping("/{earningId}/status")
    public ResponseEntity<CleanerEarning> markEarningAsPaid(
            @PathVariable Long earningId,
            @Valid @RequestBody CleanerPayoutRequest request,
            Authentication authentication) {

        User user = getLoggedInUser(authentication.getName());

        if (!"ADMIN".equals(user.getRole())) {
            throw new ForbiddenOperationException(
                    "Only admins can process cleaner payouts");
        }

        CleanerEarning updatedEarning =
                cleanerEarningService.markEarningAsPaid(
                        earningId,
                        request.getPayoutReference(),
                        user.getUserId());

        return ResponseEntity.ok(updatedEarning);
    }

    // ============================================================
    // HELPER
    // ============================================================

    private User getLoggedInUser(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Logged-in user does not exist"));
    }
}