package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.CleanerAvailabilityRequest;
import com.cleanmangaluru.dto.CleanerProfileRequest;
import com.cleanmangaluru.dto.CleanerProfileUpdateRequest;
import com.cleanmangaluru.dto.CleanerVerificationRequest;

import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.User;

import com.cleanmangaluru.exception.ResourceNotFoundException;

import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

@Service
public class CleanerProfileService {

    private final CleanerProfileRepository cleanerProfileRepository;
    private final UserRepository userRepository;

    public CleanerProfileService(
            CleanerProfileRepository cleanerProfileRepository,
            UserRepository userRepository) {

        this.cleanerProfileRepository = cleanerProfileRepository;
        this.userRepository = userRepository;
    }

    // =========================================================
    // GET ALL CLEANER PROFILES
    // =========================================================

    @Transactional(readOnly = true)
    public List<CleanerProfile> getAllCleanerProfiles(
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        // ADMIN can see all cleaner profiles.
        if ("ADMIN".equals(user.getRole())) {
            return cleanerProfileRepository.findAll();
        }

        // CLEANER can see only their own profile.
        if ("CLEANER".equals(user.getRole())) {

            Optional<CleanerProfile> profile =
                    cleanerProfileRepository.findByUserId(
                            user.getUserId()
                    );

            return profile.map(List::of).orElseGet(List::of);
        }

        // CUSTOMER can see verified, available cleaners only.
        if ("CUSTOMER".equals(user.getRole())) {

            return cleanerProfileRepository
                    .findByVerificationStatusAndAvailable(
                            "VERIFIED",
                            true
                    );
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not allowed to access cleaner profiles"
        );
    }

    // =========================================================
    // GET AVAILABLE CLEANERS
    // =========================================================

    @Transactional(readOnly = true)
    public List<CleanerProfile> getAvailableCleaners(
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        if ("CUSTOMER".equals(user.getRole())
                || "ADMIN".equals(user.getRole())
                || "CLEANER".equals(user.getRole())) {

            return cleanerProfileRepository
                    .findByVerificationStatusAndAvailable(
                            "VERIFIED",
                            true
                    );
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not allowed to access available cleaners"
        );
    }

    // =========================================================
    // GET CLEANER PROFILE BY CLEANER ID
    // =========================================================

    @Transactional(readOnly = true)
    public Optional<CleanerProfile>
    getCleanerProfileByIdForLoggedInUser(
            Long cleanerId,
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        String role = user.getRole();

        // -----------------------------------------------------
        // ADMIN CAN VIEW ANY CLEANER PROFILE
        // -----------------------------------------------------

        if ("ADMIN".equals(role)) {

            CleanerProfile cleanerProfile =
                    cleanerProfileRepository.findById(cleanerId)
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile does not exist"
                                    )
                            );

            return Optional.of(cleanerProfile);
        }

        // -----------------------------------------------------
        // CLEANER CAN VIEW ONLY THEIR OWN PROFILE
        // -----------------------------------------------------

        if ("CLEANER".equals(role)) {

            CleanerProfile cleanerProfile =
                    cleanerProfileRepository
                            .findByCleanerIdAndUserId(
                                    cleanerId,
                                    user.getUserId()
                            )
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile does not exist"
                                    )
                            );

            return Optional.of(cleanerProfile);
        }

        // -----------------------------------------------------
        // CUSTOMER CAN VIEW VERIFIED CLEANER PROFILES ONLY
        // -----------------------------------------------------

        if ("CUSTOMER".equals(role)) {

            CleanerProfile cleanerProfile =
                    cleanerProfileRepository
                            .findByCleanerIdAndVerificationStatus(
                                    cleanerId,
                                    "VERIFIED"
                            )
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile is not available"
                                    )
                            );

            return Optional.of(cleanerProfile);
        }

        // -----------------------------------------------------
        // REJECT ALL OTHER ROLES BEFORE PROFILE LOOKUP
        // -----------------------------------------------------

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not allowed to access this cleaner profile"
        );
    }

    // =========================================================
    // GET CLEANER PROFILE BY USER ID
    // =========================================================

    @Transactional(readOnly = true)
    public Optional<CleanerProfile>
    getCleanerProfileByUserIdForLoggedInUser(
            Long userId,
            String loggedInEmail) {

        User loggedInUser = getUserByEmail(loggedInEmail);

        // ADMIN can view any cleaner profile.
        if ("ADMIN".equals(loggedInUser.getRole())) {

            return cleanerProfileRepository.findByUserId(userId);
        }

        // CLEANER can view only their own profile.
        if ("CLEANER".equals(loggedInUser.getRole())) {

            if (!loggedInUser.getUserId().equals(userId)) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can access only your own cleaner profile"
                );
            }

            return cleanerProfileRepository.findByUserId(userId);
        }

        // CUSTOMER cannot search profiles by user ID.
        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not allowed to access cleaner profiles by user ID"
        );
    }

    // =========================================================
    // APPLY TO BECOME A CLEANER
    // =========================================================

    @Transactional
    public CleanerProfile createCleanerProfileForLoggedInUser(
            CleanerProfileRequest request,
            String loggedInEmail) {

        User applicant = getUserByEmail(loggedInEmail);

        // Only active customers can apply.
        if (!Boolean.TRUE.equals(applicant.getActive())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Inactive users cannot apply to become cleaners"
            );
        }

        if (!"CUSTOMER".equals(applicant.getRole())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only customers can apply to become cleaners"
            );
        }

        // Prevent duplicate applications.
        if (cleanerProfileRepository
                .findByUserId(applicant.getUserId())
                .isPresent()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A cleaner application already exists for this account"
            );
        }

        CleanerProfile cleanerProfile = new CleanerProfile();

        // Use the authenticated user's ID.
        cleanerProfile.setUserId(applicant.getUserId());

        cleanerProfile.setExperienceYears(
                request.getExperienceYears()
        );

        cleanerProfile.setVerificationStatus("PENDING");
        cleanerProfile.setRating(BigDecimal.ZERO);
        cleanerProfile.setTotalJobsCompleted(0);

        // Pending applicants cannot receive bookings.
        cleanerProfile.setAvailable(false);

        return cleanerProfileRepository.save(cleanerProfile);
    }

    // =========================================================
    // UPDATE CLEANER AVAILABILITY
    // =========================================================

    @Transactional
    public CleanerProfile updateAvailabilityForLoggedInUser(
            Long cleanerId,
            CleanerAvailabilityRequest request,
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        String role = user.getRole();

        // Reject unauthorized roles before accessing or locking
        // a cleaner profile.
        if (!"ADMIN".equals(role) && !"CLEANER".equals(role)) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You are not allowed to update cleaner availability"
            );
        }

        CleanerProfile cleanerProfile;

        // -----------------------------------------------------
        // ADMIN CAN UPDATE ANY CLEANER PROFILE
        // -----------------------------------------------------

        if ("ADMIN".equals(role)) {

            // Acquire the existing pessimistic write lock.
            cleanerProfile = cleanerProfileRepository
                    .findByCleanerIdForUpdate(cleanerId)
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Cleaner profile does not exist"
                            )
                    );

            // Do not make pending or rejected profiles available.
            if (Boolean.TRUE.equals(request.getAvailable())
                    && !"VERIFIED".equals(
                            cleanerProfile.getVerificationStatus())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Only verified cleaners can be made available"
                );
            }
        }

        // -----------------------------------------------------
        // CLEANER CAN UPDATE ONLY THEIR OWN PROFILE
        // -----------------------------------------------------

        else {

            // First perform a normal read without acquiring
            // a pessimistic write lock.
            CleanerProfile existingProfile =
                    cleanerProfileRepository.findById(cleanerId)
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile does not exist"
                                    )
                            );

            // Check ownership before acquiring a write lock.
            if (!Objects.equals(
                    existingProfile.getUserId(),
                    user.getUserId())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can update only your own availability"
                );
            }

            // Acquire a lock only when both cleaner ID and
            // authenticated user ID match.
            cleanerProfile = cleanerProfileRepository
                    .findByCleanerIdAndUserIdForUpdate(
                            cleanerId,
                            user.getUserId()
                    )
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Cleaner profile does not exist"
                            )
                    );

            // Only verified cleaners can change availability.
            if (!"VERIFIED".equals(
                    cleanerProfile.getVerificationStatus())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "Only verified cleaners can change availability"
                );
            }
        }

        cleanerProfile.setAvailable(request.getAvailable());

        return cleanerProfileRepository.save(cleanerProfile);
    }

    // =========================================================
    // ADMIN APPROVES OR REJECTS CLEANER APPLICATION
    // =========================================================

    @Transactional
    public CleanerProfile updateVerificationStatusForLoggedInUser(
            Long cleanerId,
            CleanerVerificationRequest request,
            String loggedInEmail) {

        User admin = getUserByEmail(loggedInEmail);

        // Only administrators can approve or reject applications.
        if (!"ADMIN".equals(admin.getRole())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only administrators can verify or reject cleaners"
            );
        }

        // Acquire the same pessimistic write lock.
        CleanerProfile cleanerProfile =
                cleanerProfileRepository.findByCleanerIdForUpdate(cleanerId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"
                                )
                        );

        User applicant = userRepository.findById(
                cleanerProfile.getUserId()
        ).orElseThrow(() ->
                new ResourceNotFoundException(
                        "The user associated with this cleaner profile does not exist"
                )
        );

        String status = request.getVerificationStatus();

        // -----------------------------------------------------
        // APPROVE APPLICATION
        // -----------------------------------------------------

        if ("VERIFIED".equals(status)) {

            if (!Boolean.TRUE.equals(applicant.getActive())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "An inactive user cannot be approved as a cleaner"
                );
            }

            /*
             * Do not promote administrators or unrelated roles
             * through the cleaner application workflow.
             */
            if (!"CUSTOMER".equals(applicant.getRole())
                    && !"CLEANER".equals(applicant.getRole())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This account cannot be approved as a cleaner"
                );
            }

            // Update the associated user's role.
            applicant.setRole("CLEANER");

            userRepository.save(applicant);

            // Update the cleaner profile.
            cleanerProfile.setVerificationStatus("VERIFIED");

            // Approval does not automatically enable availability.
            cleanerProfile.setAvailable(false);
        }

        // -----------------------------------------------------
        // REJECT APPLICATION
        // -----------------------------------------------------

        else if ("REJECTED".equals(status)) {

            /*
             * Rejection is intended for customer applications.
             * Do not silently downgrade an existing CLEANER account.
             */
            if (!"CUSTOMER".equals(applicant.getRole())) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Only a customer application can be rejected through this workflow"
                );
            }

            cleanerProfile.setVerificationStatus("REJECTED");
            cleanerProfile.setAvailable(false);
        }

        // -----------------------------------------------------
        // INVALID STATUS
        // -----------------------------------------------------

        else {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Verification status must be VERIFIED or REJECTED"
            );
        }

        return cleanerProfileRepository.save(cleanerProfile);
    }

    // =========================================================
    // UPDATE CLEANER PROFILE
    // =========================================================

    @Transactional
    public CleanerProfile updateCleanerProfileForLoggedInUser(
            Long cleanerId,
            CleanerProfileUpdateRequest request,
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        String role = user.getRole();

        // -----------------------------------------------------
        // ADMIN CAN UPDATE ANY CLEANER PROFILE
        // -----------------------------------------------------

        if ("ADMIN".equals(role)) {

            CleanerProfile cleanerProfile =
                    cleanerProfileRepository.findById(cleanerId)
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile does not exist"
                                    )
                            );

            cleanerProfile.setExperienceYears(
                    request.getExperienceYears()
            );

            return cleanerProfileRepository.save(cleanerProfile);
        }

        // -----------------------------------------------------
        // CLEANER CAN UPDATE ONLY THEIR OWN PROFILE
        // -----------------------------------------------------

        if ("CLEANER".equals(role)) {

            // Ownership-scoped database query.
            // The query cannot return another cleaner's profile.
            CleanerProfile cleanerProfile =
                    cleanerProfileRepository
                            .findByCleanerIdAndUserId(
                                    cleanerId,
                                    user.getUserId()
                            )
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile does not exist"
                                    )
                            );

            cleanerProfile.setExperienceYears(
                    request.getExperienceYears()
            );

            return cleanerProfileRepository.save(cleanerProfile);
        }

        // -----------------------------------------------------
        // REJECT ALL OTHER ROLES BEFORE PROFILE LOOKUP
        // -----------------------------------------------------

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You are not allowed to update cleaner profiles"
        );
    }

    // =========================================================
    // HELPER METHOD
    // =========================================================

    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Logged-in user does not exist"
                        )
                );
    }
}