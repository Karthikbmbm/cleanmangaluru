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

import org.springframework.stereotype.Service;

import java.util.List;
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

    public List<CleanerProfile> getAllCleanerProfiles(
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        // ADMIN can see all cleaner profiles
        if ("ADMIN".equals(user.getRole())) {
            return cleanerProfileRepository.findAll();
        }

        // CLEANER can see only their own profile
        if ("CLEANER".equals(user.getRole())) {

            Optional<CleanerProfile> profile =
                    cleanerProfileRepository.findByUserId(
                            user.getUserId()
                    );

            return profile.map(List::of).orElseGet(List::of);
        }

        // CUSTOMER can see available cleaners
        // but not all cleaner profile details
        if ("CUSTOMER".equals(user.getRole())) {

            return cleanerProfileRepository
                    .findByVerificationStatusAndAvailable(
                            "VERIFIED",
                            true
                    );
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access cleaner profiles"
        );
    }


    // =========================================================
    // GET AVAILABLE CLEANERS
    // =========================================================

    public List<CleanerProfile> getAvailableCleaners(
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        /*
         * Customers need to see available cleaners
         * for booking.
         *
         * Admins can also see available cleaners.
         *
         * Cleaners can see available cleaners as well.
         */

        if ("CUSTOMER".equals(user.getRole())
                || "ADMIN".equals(user.getRole())
                || "CLEANER".equals(user.getRole())) {

            return cleanerProfileRepository
                    .findByVerificationStatusAndAvailable(
                            "VERIFIED",
                            true
                    );
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access available cleaners"
        );
    }


    // =========================================================
    // GET CLEANER BY ID
    // =========================================================

    public Optional<CleanerProfile>
    getCleanerProfileByIdForLoggedInUser(
            Long cleanerId,
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        CleanerProfile cleanerProfile =
                cleanerProfileRepository.findById(cleanerId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"
                                )
                        );

        // ADMIN can view any cleaner
        if ("ADMIN".equals(user.getRole())) {
            return Optional.of(cleanerProfile);
        }

        // CLEANER can view only their own profile
        if ("CLEANER".equals(user.getRole())) {

            if (!cleanerProfile.getUserId()
                    .equals(user.getUserId())) {

                throw new ResourceNotFoundException(
                        "You can access only your own cleaner profile"
                );
            }

            return Optional.of(cleanerProfile);
        }

        // CUSTOMER can view only VERIFIED cleaners
        if ("CUSTOMER".equals(user.getRole())) {

            if (!"VERIFIED".equals(
                    cleanerProfile.getVerificationStatus())) {

                throw new ResourceNotFoundException(
                        "Cleaner profile is not available"
                );
            }

            return Optional.of(cleanerProfile);
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access this cleaner profile"
        );
    }


    // =========================================================
    // GET CLEANER BY USER ID
    // =========================================================

    public Optional<CleanerProfile>
    getCleanerProfileByUserIdForLoggedInUser(
            Long userId,
            String loggedInEmail) {

        User loggedInUser = getUserByEmail(loggedInEmail);

        // ADMIN can view any cleaner profile
        if ("ADMIN".equals(loggedInUser.getRole())) {

            return cleanerProfileRepository
                    .findByUserId(userId);
        }

        // CLEANER can view only their own profile
        if ("CLEANER".equals(loggedInUser.getRole())) {

            if (!loggedInUser.getUserId().equals(userId)) {

                throw new ResourceNotFoundException(
                        "You can access only your own cleaner profile"
                );
            }

            return cleanerProfileRepository
                    .findByUserId(userId);
        }

        // CUSTOMER is not allowed to search profiles by user ID
        throw new ResourceNotFoundException(
                "You are not allowed to access cleaner profile by user ID"
        );
    }


    // =========================================================
    // CREATE CLEANER PROFILE
    // =========================================================

    public CleanerProfile createCleanerProfileForLoggedInUser(
            CleanerProfileRequest request,
            String loggedInEmail) {

        User loggedInUser = getUserByEmail(loggedInEmail);

        /*
         * Only ADMIN can create a cleaner profile.
         *
         * This prevents a customer from creating
         * a cleaner profile for another user.
         */

        if (!"ADMIN".equals(loggedInUser.getRole())) {

            throw new ResourceNotFoundException(
                    "Only admin can create cleaner profiles"
            );
        }

        if (!userRepository.existsById(request.getUserId())) {

            throw new ResourceNotFoundException(
                    "User does not exist"
            );
        }

        if (cleanerProfileRepository
                .findByUserId(request.getUserId())
                .isPresent()) {

            throw new ResourceNotFoundException(
                    "Cleaner profile already exists for this user"
            );
        }

        CleanerProfile cleanerProfile =
                new CleanerProfile();

        cleanerProfile.setUserId(
                request.getUserId()
        );

        cleanerProfile.setExperienceYears(
                request.getExperienceYears()
        );

        cleanerProfile.setVerificationStatus(
                "PENDING"
        );

        cleanerProfile.setRating(
                java.math.BigDecimal.ZERO
        );

        cleanerProfile.setTotalJobsCompleted(
                0
        );

        cleanerProfile.setAvailable(
                true
        );

        return cleanerProfileRepository.save(
                cleanerProfile
        );
    }


    // =========================================================
    // UPDATE AVAILABILITY
    // =========================================================

    public CleanerProfile updateAvailabilityForLoggedInUser(
            Long cleanerId,
            CleanerAvailabilityRequest request,
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        CleanerProfile cleanerProfile =
                cleanerProfileRepository.findById(cleanerId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"
                                )
                        );

        // ADMIN can update any cleaner availability
        if ("ADMIN".equals(user.getRole())) {

            cleanerProfile.setAvailable(
                    request.getAvailable()
            );

            return cleanerProfileRepository.save(
                    cleanerProfile
            );
        }

        // CLEANER can update only their own availability
        if ("CLEANER".equals(user.getRole())) {

            if (!cleanerProfile.getUserId()
                    .equals(user.getUserId())) {

                throw new ResourceNotFoundException(
                        "You can update only your own availability"
                );
            }

            /*
             * Cleaner should be VERIFIED before becoming available.
             */

            if (!"VERIFIED".equals(
                    cleanerProfile.getVerificationStatus())) {

                throw new ResourceNotFoundException(
                        "Only verified cleaners can change availability"
                );
            }

            cleanerProfile.setAvailable(
                    request.getAvailable()
            );

            return cleanerProfileRepository.save(
                    cleanerProfile
            );
        }

        throw new ResourceNotFoundException(
                "You are not allowed to update cleaner availability"
        );
    }


    // =========================================================
    // UPDATE VERIFICATION STATUS
    // =========================================================

    public CleanerProfile updateVerificationStatusForLoggedInUser(
            Long cleanerId,
            CleanerVerificationRequest request,
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        /*
         * Only ADMIN can verify or reject cleaners.
         */

        if (!"ADMIN".equals(user.getRole())) {

            throw new ResourceNotFoundException(
                    "Only admin can update cleaner verification status"
            );
        }

        CleanerProfile cleanerProfile =
                cleanerProfileRepository.findById(cleanerId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"
                                )
                        );

        cleanerProfile.setVerificationStatus(
                request.getVerificationStatus()
        );

        /*
         * If cleaner is not VERIFIED,
         * they should not remain available.
         */

        if (!"VERIFIED".equals(
                request.getVerificationStatus())) {

            cleanerProfile.setAvailable(false);
        }

        return cleanerProfileRepository.save(
                cleanerProfile
        );
    }


    // =========================================================
    // UPDATE CLEANER PROFILE
    // =========================================================

    public CleanerProfile updateCleanerProfileForLoggedInUser(
            Long cleanerId,
            CleanerProfileUpdateRequest request,
            String loggedInEmail) {

        User user = getUserByEmail(loggedInEmail);

        CleanerProfile cleanerProfile =
                cleanerProfileRepository.findById(cleanerId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"
                                )
                        );

        // ADMIN can update any cleaner profile
        if ("ADMIN".equals(user.getRole())) {

            cleanerProfile.setExperienceYears(
                    request.getExperienceYears()
            );

            return cleanerProfileRepository.save(
                    cleanerProfile
            );
        }

        // CLEANER can update only their own profile
        if ("CLEANER".equals(user.getRole())) {

            if (!cleanerProfile.getUserId()
                    .equals(user.getUserId())) {

                throw new ResourceNotFoundException(
                        "You can update only your own cleaner profile"
                );
            }

            cleanerProfile.setExperienceYears(
                    request.getExperienceYears()
            );

            return cleanerProfileRepository.save(
                    cleanerProfile
            );
        }

        throw new ResourceNotFoundException(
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