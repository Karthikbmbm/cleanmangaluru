package com.cleanmangaluru.service;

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
class CleanerProfileRetrievalAuthorizationTest {

    private static final String EMAIL = "user@test.com";

    private static final Long CLEANER_ID = 100L;
    private static final Long USER_ID = 10L;

    @Mock
    private CleanerProfileRepository cleanerProfileRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CleanerProfileService cleanerProfileService;

    // =========================================================
    // ADMIN RETRIEVAL
    // =========================================================

    @Test
    void shouldAllowAdminToRetrieveAnyCleanerProfile() {

        mockLoggedInUser("ADMIN");

        CleanerProfile profile = mock(CleanerProfile.class);

        when(cleanerProfileRepository.findById(CLEANER_ID))
                .thenReturn(Optional.of(profile));

        Optional<CleanerProfile> result =
                cleanerProfileService
                        .getCleanerProfileByIdForLoggedInUser(
                                CLEANER_ID,
                                EMAIL
                        );

        assertTrue(result.isPresent());
        assertSame(profile, result.orElseThrow());

        verify(cleanerProfileRepository)
                .findById(CLEANER_ID);

        verify(cleanerProfileRepository, never())
                .findByCleanerIdAndUserId(anyLong(), anyLong());

        verify(cleanerProfileRepository, never())
                .findByCleanerIdAndVerificationStatus(
                        anyLong(),
                        anyString()
                );
    }

    // =========================================================
    // CLEANER OWN PROFILE
    // =========================================================

    @Test
    void shouldAllowCleanerToRetrieveOwnProfile() {

        User user = mockLoggedInUser("CLEANER");

        when(user.getUserId()).thenReturn(USER_ID);

        CleanerProfile ownProfile = mock(CleanerProfile.class);

        when(cleanerProfileRepository
                .findByCleanerIdAndUserId(
                        CLEANER_ID,
                        USER_ID
                ))
                .thenReturn(Optional.of(ownProfile));

        Optional<CleanerProfile> result =
                cleanerProfileService
                        .getCleanerProfileByIdForLoggedInUser(
                                CLEANER_ID,
                                EMAIL
                        );

        assertTrue(result.isPresent());
        assertSame(ownProfile, result.orElseThrow());

        verify(cleanerProfileRepository)
                .findByCleanerIdAndUserId(
                        CLEANER_ID,
                        USER_ID
                );

        // Cleaner must not use unrestricted profile lookup.
        verify(cleanerProfileRepository, never())
                .findById(anyLong());

        verify(cleanerProfileRepository, never())
                .findByCleanerIdAndVerificationStatus(
                        anyLong(),
                        anyString()
                );
    }

    // =========================================================
    // CLEANER ACCESSING ANOTHER PROFILE
    // =========================================================

    @Test
    void shouldNotFindAnotherCleanersProfile() {

        User user = mockLoggedInUser("CLEANER");

        when(user.getUserId()).thenReturn(USER_ID);

        when(cleanerProfileRepository
                .findByCleanerIdAndUserId(
                        CLEANER_ID,
                        USER_ID
                ))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerProfileService
                        .getCleanerProfileByIdForLoggedInUser(
                                CLEANER_ID,
                                EMAIL
                        )
        );

        verify(cleanerProfileRepository)
                .findByCleanerIdAndUserId(
                        CLEANER_ID,
                        USER_ID
                );

        verify(cleanerProfileRepository, never())
                .findById(anyLong());
    }

    // =========================================================
    // CUSTOMER ACCESS TO VERIFIED PROFILE
    // =========================================================

    @Test
    void shouldAllowCustomerToRetrieveVerifiedCleanerProfile() {

        mockLoggedInUser("CUSTOMER");

        CleanerProfile verifiedProfile =
                mock(CleanerProfile.class);

        when(cleanerProfileRepository
                .findByCleanerIdAndVerificationStatus(
                        CLEANER_ID,
                        "VERIFIED"
                ))
                .thenReturn(Optional.of(verifiedProfile));

        Optional<CleanerProfile> result =
                cleanerProfileService
                        .getCleanerProfileByIdForLoggedInUser(
                                CLEANER_ID,
                                EMAIL
                        );

        assertTrue(result.isPresent());
        assertSame(verifiedProfile, result.orElseThrow());

        verify(cleanerProfileRepository)
                .findByCleanerIdAndVerificationStatus(
                        CLEANER_ID,
                        "VERIFIED"
                );

        // Customer must not use an unrestricted lookup.
        verify(cleanerProfileRepository, never())
                .findById(anyLong());

        verify(cleanerProfileRepository, never())
                .findByCleanerIdAndUserId(anyLong(), anyLong());
    }

    // =========================================================
    // CUSTOMER ACCESS TO UNVERIFIED PROFILE
    // =========================================================

    @Test
    void shouldRejectCustomerWhenCleanerIsNotVerified() {

        mockLoggedInUser("CUSTOMER");

        when(cleanerProfileRepository
                .findByCleanerIdAndVerificationStatus(
                        CLEANER_ID,
                        "VERIFIED"
                ))
                .thenReturn(Optional.empty());

        assertThrows(
                ResourceNotFoundException.class,
                () -> cleanerProfileService
                        .getCleanerProfileByIdForLoggedInUser(
                                CLEANER_ID,
                                EMAIL
                        )
        );

        verify(cleanerProfileRepository)
                .findByCleanerIdAndVerificationStatus(
                        CLEANER_ID,
                        "VERIFIED"
                );

        verify(cleanerProfileRepository, never())
                .findById(anyLong());
    }

    // =========================================================
    // UNAUTHORIZED ROLE
    // =========================================================

    @Test
    void shouldRejectUnauthorizedRoleBeforeProfileLookup() {

        mockLoggedInUser("SUPPORT");

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cleanerProfileService
                        .getCleanerProfileByIdForLoggedInUser(
                                CLEANER_ID,
                                EMAIL
                        )
        );

        assertEquals(
                HttpStatus.FORBIDDEN,
                exception.getStatusCode()
        );

        // Unsupported role must not query cleaner profiles.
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