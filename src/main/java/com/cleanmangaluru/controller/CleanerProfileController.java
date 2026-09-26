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

    @GetMapping
    public List<CleanerProfile> getAllCleanerProfiles(
            Authentication authentication) {

        return cleanerProfileService
                .getAllCleanerProfiles(authentication.getName());
    }

    @GetMapping("/available")
    public List<CleanerProfile> getAvailableCleaners(
            Authentication authentication) {

        return cleanerProfileService
                .getAvailableCleaners(authentication.getName());
    }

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

    @PostMapping
    public CleanerProfile createCleanerProfile(
            @Valid @RequestBody CleanerProfileRequest request,
            Authentication authentication) {

        return cleanerProfileService
                .createCleanerProfileForLoggedInUser(
                        request,
                        authentication.getName()
                );
    }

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