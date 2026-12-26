package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.CleanerProfileUpdateRequest;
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
class CleanerProfileUpdateAuthorizationTest {

    private static final String EMAIL = "user@test.com";

    private static final Long CLEANER_ID = 100L;
    private static final Long CLEANER_USER_ID = 10L;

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
    void shouldRejectCustomerBeforeLookingUpCleanerProfile() {

        mockLoggedInUser("CUSTOMER");

        CleanerProfileUpdateRequest request =
                mock(CleanerProfileUpdateRequest.class);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cleanerProfileService
                        .updateCleanerProfileForLoggedInUser(
                                CLEANER_ID,
                                request,
                                EMAIL
                        )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        // Customer must not access cleaner profiles.
        verifyNoInteractions(cleanerProfileRepository);
    }

    // =========================================================
    // CLEANER OWNERSHIP AUTHORIZATION
    // =========================================================

    @Test
    void shouldAllowCleanerToUpdateOwnProfile() {

        User cleaner = mockLoggedInUser("CLEANER");

        when(cleaner.getUserId()).thenReturn(CLEANER_USER_ID);

        CleanerProfileUpdateRequest request =
                mock(CleanerProfileUpdateRequest.class);

        CleanerProfile ownProfile = mock(CleanerProfile.class);

        when(cleanerProfileRepository
                .findByCleanerIdAndUserId(
                        CLEANER_ID,
                        CLEANER_USER_ID
                ))
                .thenReturn(Optional.of(ownProfile));

        when(cleanerProfileRepository.save(ownProfile))
                .thenReturn(ownProfile);

        CleanerProfile result =
                cleanerProfileService.updateCleanerProfileForLoggedInUser(
                        CLEANER_ID,
                        request,
                        EMAIL
                );

        assertSame(ownProfile, result);

        verify(cleanerProfileRepository)
                .findByCleanerIdAndUserId(
                        CLEANER_ID,
                        CLEANER_USER_ID
                );

        verify(ownProfile)
                .setExperienceYears(request.getExperienceYears());

        verify(cleanerProfileRepository)
                .save(ownProfile);

        // Cleaner must not use the unrestricted profile lookup.
        verify(cleanerProfileRepository, never())
                .findById(anyLong());
    }

    @Test
    void shouldNotFindAnotherCleanersProfile() {

        User cleaner = mockLoggedInUser("CLEANER");

        when(cleaner.getUserId()).thenReturn(CLEANER_USER_ID);

        CleanerProfileUpdateRequest request =
                mock(CleanerProfileUpdateRequest.class);

        // The ownership-scoped query finds no matching profile.
        when(cleanerProfileRepository
                .findByCleanerIdAndUserId(
                        CLEANER_ID,
                        CLEANER_USER_ID
                ))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerProfileService
                        .updateCleanerProfileForLoggedInUser(
                                CLEANER_ID,
                                request,
                                EMAIL
                        )
        );

        verify(cleanerProfileRepository)
                .findByCleanerIdAndUserId(
                        CLEANER_ID,
                        CLEANER_USER_ID
                );

        verify(cleanerProfileRepository, never())
                .findById(anyLong());

        verify(cleanerProfileRepository, never())
                .save(any(CleanerProfile.class));
    }

    // =========================================================
    // ADMIN AUTHORIZATION
    // =========================================================

    @Test
    void shouldAllowAdminToUpdateAnyCleanerProfile() {

        mockLoggedInUser("ADMIN");

        CleanerProfileUpdateRequest request =
                mock(CleanerProfileUpdateRequest.class);

        CleanerProfile cleanerProfile =
                mock(CleanerProfile.class);

        when(cleanerProfileRepository.findById(CLEANER_ID))
                .thenReturn(Optional.of(cleanerProfile));

        when(cleanerProfileRepository.save(cleanerProfile))
                .thenReturn(cleanerProfile);

        CleanerProfile result =
                cleanerProfileService.updateCleanerProfileForLoggedInUser(
                        CLEANER_ID,
                        request,
                        EMAIL
                );

        assertSame(cleanerProfile, result);

        verify(cleanerProfileRepository)
                .findById(CLEANER_ID);

        verify(cleanerProfileRepository, never())
                .findByCleanerIdAndUserId(
                        anyLong(),
                        anyLong()
                );

        verify(cleanerProfile)
                .setExperienceYears(request.getExperienceYears());

        verify(cleanerProfileRepository)
                .save(cleanerProfile);
    }

    // =========================================================
    // UNKNOWN ROLE AUTHORIZATION
    // =========================================================

    @Test
    void shouldRejectUnknownRoleBeforeLookingUpCleanerProfile() {

        mockLoggedInUser("SUPPORT");

        CleanerProfileUpdateRequest request =
                mock(CleanerProfileUpdateRequest.class);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cleanerProfileService
                        .updateCleanerProfileForLoggedInUser(
                                CLEANER_ID,
                                request,
                                EMAIL
                        )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        verifyNoInteractions(cleanerProfileRepository);
    }

    // =========================================================
    // TEST HELPER
    // =========================================================

    private User mockLoggedInUser(String role) {

        User user = mock(User.class);

        when(user.getRole()).thenReturn(role);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        return user;
    }
}