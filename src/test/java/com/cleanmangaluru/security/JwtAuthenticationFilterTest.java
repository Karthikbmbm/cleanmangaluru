
package com.cleanmangaluru.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import java.util.Optional;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.repository.UserRepository;
import com.cleanmangaluru.service.JwtService;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private UserRepository userRepository;

    private JwtAuthenticationFilter filter;

    private static final String EMAIL = "customer@test.com";
    private static final String TOKEN = "valid-test-token";

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        filter = new JwtAuthenticationFilter(
                jwtService,
                userRepository
        );
    }

    @AfterEach
    void cleanUp() {
        SecurityContextHolder.clearContext();
    }

    private User createUser(String role, Boolean active) {

        User user = new User();

        user.setUserId(100L);
        user.setEmail(EMAIL);
        user.setRole(role);
        user.setActive(active);

        return user;
    }

    private MockHttpServletRequest createAuthenticatedRequest() {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        request.addHeader(
                "Authorization",
                "Bearer " + TOKEN
        );

        return request;
    }

    @Test
    void requestWithoutBearerTokenContinuesWithoutAuthentication()
            throws Exception {

        MockHttpServletRequest request =
                new MockHttpServletRequest();

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());

        verifyNoInteractions(jwtService, userRepository);
    }

    @Test
    void validTokenAuthenticatesActiveCustomer()
            throws Exception {

        User user = createUser("CUSTOMER", true);

        when(jwtService.extractEmail(TOKEN))
                .thenReturn(EMAIL);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        MockHttpServletRequest request =
                createAuthenticatedRequest();

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());

        assertNotNull(
                SecurityContextHolder.getContext()
                        .getAuthentication()
        );

        assertEquals(
                EMAIL,
                SecurityContextHolder.getContext()
                        .getAuthentication()
                        .getPrincipal()
        );

        assertEquals(
                "ROLE_CUSTOMER",
                SecurityContextHolder.getContext()
                        .getAuthentication()
                        .getAuthorities()
                        .iterator()
                        .next()
                        .getAuthority()
        );

        verify(jwtService).extractEmail(TOKEN);
        verify(userRepository).findByEmail(EMAIL);

        verify(jwtService, never()).extractRole(TOKEN);
    }

    @Test
    void databaseRoleIsUsedInsteadOfTokenRole()
            throws Exception {

        User user = createUser("ADMIN", true);

        when(jwtService.extractEmail(TOKEN))
                .thenReturn(EMAIL);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        MockHttpServletRequest request =
                createAuthenticatedRequest();

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                request,
                response,
                new MockFilterChain()
        );

        assertEquals(
                "ROLE_ADMIN",
                SecurityContextHolder.getContext()
                        .getAuthentication()
                        .getAuthorities()
                        .iterator()
                        .next()
                        .getAuthority()
        );

        verify(jwtService, never()).extractRole(TOKEN);
    }

    @Test
    void invalidTokenReturnsUnauthorized()
            throws Exception {

        when(jwtService.extractEmail(TOKEN))
                .thenThrow(
                        new IllegalArgumentException("Invalid token")
                );

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                createAuthenticatedRequest(),
                response,
                new MockFilterChain()
        );

        assertEquals(401, response.getStatus());

        assertNull(
                SecurityContextHolder.getContext()
                        .getAuthentication()
        );

        verifyNoInteractions(userRepository);
    }

    @Test
    void missingUserReturnsUnauthorized()
            throws Exception {

        when(jwtService.extractEmail(TOKEN))
                .thenReturn(EMAIL);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                createAuthenticatedRequest(),
                response,
                new MockFilterChain()
        );

        assertEquals(401, response.getStatus());

        assertNull(
                SecurityContextHolder.getContext()
                        .getAuthentication()
        );
    }

    @Test
    void inactiveUserReturnsUnauthorized()
            throws Exception {

        User user = createUser("CUSTOMER", false);

        when(jwtService.extractEmail(TOKEN))
                .thenReturn(EMAIL);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                createAuthenticatedRequest(),
                response,
                new MockFilterChain()
        );

        assertEquals(401, response.getStatus());

        assertNull(
                SecurityContextHolder.getContext()
                        .getAuthentication()
        );
    }

    @Test
    void unsupportedRoleReturnsUnauthorized()
            throws Exception {

        User user = createUser("UNKNOWN", true);

        when(jwtService.extractEmail(TOKEN))
                .thenReturn(EMAIL);

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.of(user));

        MockHttpServletResponse response =
                new MockHttpServletResponse();

        filter.doFilter(
                createAuthenticatedRequest(),
                response,
                new MockFilterChain()
        );

        assertEquals(401, response.getStatus());

        assertNull(
                SecurityContextHolder.getContext()
                        .getAuthentication()
        );
    }

    @Test
    void databaseFailureIsNotTreatedAsInvalidToken()
            throws Exception {

        when(jwtService.extractEmail(TOKEN))
                .thenReturn(EMAIL);

        when(userRepository.findByEmail(EMAIL))
                .thenThrow(
                        new IllegalStateException(
                                "Database unavailable"
                        )
                );

        assertThrows(
                IllegalStateException.class,
                () -> filter.doFilter(
                        createAuthenticatedRequest(),
                        new MockHttpServletResponse(),
                        new MockFilterChain()
                )
        );
    }
}
