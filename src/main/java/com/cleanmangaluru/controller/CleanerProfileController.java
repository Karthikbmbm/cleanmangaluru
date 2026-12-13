package com.cleanmangaluru.controller;

import com.cleanmangaluru.dto.CleanerAvailabilityRequest;
import com.cleanmangaluru.dto.CleanerProfileRequest;
import com.cleanmangaluru.dto.CleanerProfileUpdateRequest;
import com.cleanmangaluru.dto.CleanerVerificationRequest;

import com.cleanmangaluru.entity.CleanerProfile;

import com.cleanmangaluru.service.CleanerProfileService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/cleaners")
public class CleanerProfileController {

    private final CleanerProfileService cleanerProfileService;

    public CleanerProfileController(
            CleanerProfileService cleanerProfileService) {

        this.cleanerProfileService = cleanerProfileService;
    }

    /*
     * GET ALL CLEANER PROFILES
     *
     * ADMIN:
     * Can view all cleaner profiles.
     *
     * CLEANER:
     * Can view their own profile.
     *
     * CUSTOMER:
     * Can view verified, available cleaners.
     */

    @GetMapping
    public List<CleanerProfile> getAllCleanerProfiles(
            Authentication authentication) {

        return cleanerProfileService.getAllCleanerProfiles(
                authentication.getName()
        );
    }

    /*
     * GET AVAILABLE CLEANERS
     */

    @GetMapping("/available")
    public List<CleanerProfile> getAvailableCleaners(
            Authentication authentication) {

        return cleanerProfileService.getAvailableCleaners(
                authentication.getName()
        );
    }

    /*
     * GET CLEANER PROFILE BY CLEANER ID
     */

    @GetMapping("/{cleanerId}")
    public Optional<CleanerProfile> getCleanerProfileById(
            @PathVariable Long cleanerId,
            Authentication authentication) {

        return cleanerProfileService
                .getCleanerProfileByIdForLoggedInUser(
                        cleanerId,
                        authentication.getName()
                );
    }

    /*
     * GET CLEANER PROFILE BY USER ID
     *
     * ADMIN:
     * Can view any user's cleaner profile.
     *
     * CLEANER:
     * Can view their own profile only.
     */

    @GetMapping("/user/{userId}")
    public Optional<CleanerProfile> getCleanerProfileByUserId(
            @PathVariable Long userId,
            Authentication authentication) {

        return cleanerProfileService
                .getCleanerProfileByUserIdForLoggedInUser(
                        userId,
                        authentication.getName()
                );
    }

    /*
     * APPLY TO BECOME A CLEANER
     *
     * POST /api/cleaners
     *
     * The applicant's identity comes from Authentication.
     * The request does not accept a userId.
     */

    @PostMapping
    public CleanerProfile applyToBecomeCleaner(
            @Valid @RequestBody CleanerProfileRequest request,
            Authentication authentication) {

        return cleanerProfileService
                .createCleanerProfileForLoggedInUser(
                        request,
                        authentication.getName()
                );
    }

    /*
     * UPDATE CLEANER PROFILE
     *
     * ADMIN:
     * Can update any cleaner profile.
     *
     * CLEANER:
     * Can update their own profile only.
     */

    @PutMapping("/{cleanerId}")
    public CleanerProfile updateCleanerProfile(
            @PathVariable Long cleanerId,
            @Valid @RequestBody CleanerProfileUpdateRequest request,
            Authentication authentication) {

        return cleanerProfileService
                .updateCleanerProfileForLoggedInUser(
                        cleanerId,
                        request,
                        authentication.getName()
                );
    }

    /*
     * UPDATE CLEANER AVAILABILITY
     */

    @PutMapping("/{cleanerId}/availability")
    public CleanerProfile updateAvailability(
            @PathVariable Long cleanerId,
            @Valid @RequestBody CleanerAvailabilityRequest request,
            Authentication authentication) {

        return cleanerProfileService
                .updateAvailabilityForLoggedInUser(
                        cleanerId,
                        request,
                        authentication.getName()
                );
    }

    /*
     * ADMIN APPROVES OR REJECTS A CLEANER APPLICATION
     *
     * PUT /api/cleaners/{cleanerId}/verification
     */

    @PutMapping("/{cleanerId}/verification")
    public CleanerProfile updateVerificationStatus(
            @PathVariable Long cleanerId,
            @Valid @RequestBody CleanerVerificationRequest request,
            Authentication authentication) {

        return cleanerProfileService
                .updateVerificationStatusForLoggedInUser(
                        cleanerId,
                        request,
                        authentication.getName()
                );
    }
}