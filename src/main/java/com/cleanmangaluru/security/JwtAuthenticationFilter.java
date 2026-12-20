package com.cleanmangaluru.security;

import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.repository.UserRepository;
import com.cleanmangaluru.service.JwtService;

import io.jsonwebtoken.ExpiredJwtException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger logger =
            LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(
            JwtService jwtService,
            UserRepository userRepository) {

        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authorizationHeader =
                request.getHeader("Authorization");

        // Continue if no Bearer token is supplied.
        if (authorizationHeader == null
                || !authorizationHeader.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;
        }

        String token = authorizationHeader.substring(7).trim();

        if (token.isEmpty()) {
            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Bearer token is empty"
            );
            return;
        }

        String email;

        // Validate JWT and extract email.
        try {

            email = jwtService.extractEmail(token);

            if (email == null || email.isBlank()) {

                SecurityContextHolder.clearContext();

                response.sendError(
                        HttpServletResponse.SC_UNAUTHORIZED,
                        "Invalid authentication token"
                );
                return;
            }

        } catch (ExpiredJwtException e) {

            SecurityContextHolder.clearContext();

            logger.warn(
                    "Expired JWT received for request: {}",
                    request.getRequestURI()
            );

            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "JWT token has expired"
            );
            return;

        } catch (Exception e) {

            SecurityContextHolder.clearContext();

            logger.warn(
                    "Invalid JWT received for request {}: {}",
                    request.getRequestURI(),
                    e.getClass().getSimpleName()
            );

            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid or expired authentication token"
            );
            return;
        }

        // Fetch the latest user information from MySQL.
        // Database errors are allowed to propagate rather than
        // incorrectly treating them as invalid JWTs.
        User user = userRepository.findByEmail(email).orElse(null);

        // Reject deleted or inactive users.
        // Null active status is also treated as inactive.
        if (user == null || !Boolean.TRUE.equals(user.getActive())) {

            SecurityContextHolder.clearContext();

            logger.warn(
                    "Authentication rejected for missing or inactive user"
            );

            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid or inactive account"
            );
            return;
        }

        // Use the current database role instead of trusting
        // the role previously stored inside the JWT.
        String role = user.getRole();

        if (role == null || role.isBlank()) {

            SecurityContextHolder.clearContext();

            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid user role"
            );
            return;
        }

        // Normalize the role.
        role = role.trim().toUpperCase(Locale.ROOT);

        // Support both CUSTOMER and ROLE_CUSTOMER formats.
        if (role.startsWith("ROLE_")) {
            role = role.substring(5);
        }

        // Accept only recognized application roles.
        if (!List.of("CUSTOMER", "CLEANER", "ADMIN").contains(role)) {

            SecurityContextHolder.clearContext();

            response.sendError(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Invalid user role"
            );
            return;
        }

        // Create authentication if one does not already exist.
        if (SecurityContextHolder.getContext().getAuthentication() == null) {

            SimpleGrantedAuthority authority =
                    new SimpleGrantedAuthority("ROLE_" + role);

            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(
                            user.getEmail(),
                            null,
                            List.of(authority)
                    );

            SecurityContextHolder.getContext()
                    .setAuthentication(authentication);
        }

        filterChain.doFilter(request, response);
    }
}