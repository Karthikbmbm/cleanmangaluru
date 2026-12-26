package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.CleanerAvailabilityRequest;
import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.exception.ResourceNotFoundException;
import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CleanerProfileAvailabilityAuthorizationTest {

    private static final String EMAIL = "cleaner@test.com";

    private static final Long CLEANER_ID = 100L;
    private static final Long OWNER_USER_ID = 10L;
    private static final Long OTHER_USER_ID = 20L;

    @Mock
    private CleanerProfileRepository cleanerProfileRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CleanerProfileService cleanerProfileService;

    // =========================================================
    // CUSTOMER AUTHORIZATION
    // =========================================================

    @Test
    void shouldRejectCustomerBeforeAccessingCleanerProfile() {

        mockLoggedInUser("CUSTOMER");

        CleanerAvailabilityRequest request =
                mockAvailabilityRequest();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cleanerProfileService
                        .updateAvailabilityForLoggedInUser(
                                CLEANER_ID,
                                request,
                                EMAIL
                        )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        // Customer must not access or lock cleaner profiles.
        verifyNoInteractions(cleanerProfileRepository);
    }

    // =========================================================
    // CLEANER OWNERSHIP AUTHORIZATION
    // =========================================================

    @Test
    void shouldRejectCleanerUpdatingAnotherCleanersAvailability() {

        User user = mockLoggedInUser("CLEANER");

        when(user.getUserId()).thenReturn(OWNER_USER_ID);

        CleanerAvailabilityRequest request =
                mockAvailabilityRequest();

        CleanerProfile anotherCleanersProfile =
                mockProfile();

        when(anotherCleanersProfile.getUserId())
                .thenReturn(OTHER_USER_ID);

        when(cleanerProfileRepository.findById(CLEANER_ID))
                .thenReturn(Optional.of(anotherCleanersProfile));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cleanerProfileService
                        .updateAvailabilityForLoggedInUser(
                                CLEANER_ID,
                                request,
                                EMAIL
                        )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        // Ownership mismatch must be rejected before locking.
        verify(cleanerProfileRepository)
                .findById(CLEANER_ID);

        verify(cleanerProfileRepository, never())
                .findByCleanerIdAndUserIdForUpdate(
                        anyLong(),
                        anyLong()
                );

        verify(cleanerProfileRepository, never())
                .findByCleanerIdForUpdate(anyLong());

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));
    }

    // =========================================================
    // CLEANER OWN PROFILE UPDATE
    // =========================================================

    @Test
    void shouldAllowVerifiedCleanerToUpdateOwnAvailability() {

        User user = mockLoggedInUser("CLEANER");

        when(user.getUserId()).thenReturn(OWNER_USER_ID);

        CleanerAvailabilityRequest request =
                mockAvailabilityRequest();

        when(request.getAvailable()).thenReturn(true);

        CleanerProfile ownProfile = mockProfile();

        when(ownProfile.getUserId())
                .thenReturn(OWNER_USER_ID);

        when(ownProfile.getVerificationStatus())
                .thenReturn("VERIFIED");

        when(cleanerProfileRepository.findById(CLEANER_ID))
                .thenReturn(Optional.of(ownProfile));

        when(cleanerProfileRepository
                .findByCleanerIdAndUserIdForUpdate(
                        CLEANER_ID,
                        OWNER_USER_ID
                ))
                .thenReturn(Optional.of(ownProfile));

        when(cleanerProfileRepository.save(ownProfile))
                .thenReturn(ownProfile);

        CleanerProfile result =
                cleanerProfileService.updateAvailabilityForLoggedInUser(
                        CLEANER_ID,
                        request,
                        EMAIL
                );

        assertSame(ownProfile, result);

        verify(cleanerProfileRepository)
                .findByCleanerIdAndUserIdForUpdate(
                        CLEANER_ID,
                        OWNER_USER_ID
                );

        verify(ownProfile).setAvailable(true);

        verify(cleanerProfileRepository)
                .save(ownProfile);

        // Cleaner must not use the unrestricted locking method.
        verify(cleanerProfileRepository, never())
                .findByCleanerIdForUpdate(anyLong());
    }

    // =========================================================
    // UNVERIFIED CLEANER
    // =========================================================

    @Test
    void shouldRejectUnverifiedCleanerChangingAvailability() {

        User user = mockLoggedInUser("CLEANER");

        when(user.getUserId()).thenReturn(OWNER_USER_ID);

        CleanerAvailabilityRequest request =
                mockAvailabilityRequest();

        CleanerProfile ownProfile = mockProfile();

        when(ownProfile.getUserId())
                .thenReturn(OWNER_USER_ID);

        when(ownProfile.getVerificationStatus())
                .thenReturn("PENDING");

        when(cleanerProfileRepository.findById(CLEANER_ID))
                .thenReturn(Optional.of(ownProfile));

        when(cleanerProfileRepository
                .findByCleanerIdAndUserIdForUpdate(
                        CLEANER_ID,
                        OWNER_USER_ID
                ))
                .thenReturn(Optional.of(ownProfile));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cleanerProfileService
                        .updateAvailabilityForLoggedInUser(
                                CLEANER_ID,
                                request,
                                EMAIL
                        )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));
    }

    // =========================================================
    // OWNERSHIP RECHECK DURING LOCK ACQUISITION
    // =========================================================

    @Test
    void shouldRejectWhenOwnershipScopedLockFindsNoMatchingProfile() {

        User user = mockLoggedInUser("CLEANER");

        when(user.getUserId()).thenReturn(OWNER_USER_ID);

        CleanerAvailabilityRequest request =
                mockAvailabilityRequest();

        CleanerProfile ownProfile = mockProfile();

        when(ownProfile.getUserId())
                .thenReturn(OWNER_USER_ID);

        when(cleanerProfileRepository.findById(CLEANER_ID))
                .thenReturn(Optional.of(ownProfile));

        // Ownership-scoped locking query finds no matching row.
        when(cleanerProfileRepository
                .findByCleanerIdAndUserIdForUpdate(
                        CLEANER_ID,
                        OWNER_USER_ID
                ))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerProfileService
                        .updateAvailabilityForLoggedInUser(
                                CLEANER_ID,
                                request,
                                EMAIL
                        )
        );

        verify(cleanerProfileRepository)
                .findByCleanerIdAndUserIdForUpdate(
                        CLEANER_ID,
                        OWNER_USER_ID
                );

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));
    }

    // =========================================================
    // ADMIN AUTHORIZATION
    // =========================================================

    @Test
    void shouldAllowAdminToUpdateVerifiedCleanerAvailability() {

        mockLoggedInUser("ADMIN");

        CleanerAvailabilityRequest request =
                mockAvailabilityRequest();

        when(request.getAvailable()).thenReturn(true);

        CleanerProfile cleanerProfile = mockProfile();

        when(cleanerProfile.getVerificationStatus())
                .thenReturn("VERIFIED");

        when(cleanerProfileRepository
                .findByCleanerIdForUpdate(CLEANER_ID))
                .thenReturn(Optional.of(cleanerProfile));

        when(cleanerProfileRepository.save(cleanerProfile))
                .thenReturn(cleanerProfile);

        CleanerProfile result =
                cleanerProfileService.updateAvailabilityForLoggedInUser(
                        CLEANER_ID,
                        request,
                        EMAIL
                );

        assertSame(cleanerProfile, result);

        verify(cleanerProfileRepository)
                .findByCleanerIdForUpdate(CLEANER_ID);

        verify(cleanerProfileRepository, never())
                .findByCleanerIdAndUserIdForUpdate(
                        anyLong(),
                        anyLong()
                );

        verify(cleanerProfile)
                .setAvailable(true);

        verify(cleanerProfileRepository)
                .save(cleanerProfile);
    }

    @Test
    void shouldRejectAdminMakingUnverifiedCleanerAvailable() {

        mockLoggedInUser("ADMIN");

        CleanerAvailabilityRequest request =
                mockAvailabilityRequest();

        when(request.getAvailable()).thenReturn(true);

        CleanerProfile cleanerProfile = mockProfile();

        when(cleanerProfile.getVerificationStatus())
                .thenReturn("PENDING");

        when(cleanerProfileRepository
                .findByCleanerIdForUpdate(CLEANER_ID))
                .thenReturn(Optional.of(cleanerProfile));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cleanerProfileService
                        .updateAvailabilityForLoggedInUser(
                                CLEANER_ID,
                                request,
                                EMAIL
                        )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));
    }

    // =========================================================
    // TEST HELPERS
    // =========================================================

    private User mockLoggedInUser(String role) {

        User user = mock(User.class);

        when(user.getRole()).thenReturn(role);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        return user;
    }

    private CleanerProfile mockProfile() {

        return mock(CleanerProfile.class);
    }

    private CleanerAvailabilityRequest mockAvailabilityRequest() {

        return mock(CleanerAvailabilityRequest.class);
    }
}