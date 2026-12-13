
package com.cleanmangaluru.config;

import com.cleanmangaluru.security.JwtAuthenticationFilter;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.http.HttpMethod;

import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter) {

        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
    }

    // ============================================================
    // PASSWORD ENCODER
    // ============================================================

    @Bean
    public PasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();
    }

    // ============================================================
    // PREVENT DUPLICATE SERVLET-CONTAINER FILTER REGISTRATION
    // ============================================================

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter>
            jwtAuthenticationFilterRegistration() {

        FilterRegistrationBean<JwtAuthenticationFilter> registration =
                new FilterRegistrationBean<>(jwtAuthenticationFilter);

        registration.setEnabled(false);

        return registration;
    }

    // ============================================================
    // CORS CONFIGURATION
    // ============================================================

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {

        CorsConfiguration configuration = new CorsConfiguration();

        configuration.setAllowedOrigins(
                List.of("http://localhost:5173")
        );

        configuration.setAllowedMethods(
                List.of(
                        "GET",
                        "POST",
                        "PUT",
                        "PATCH",
                        "DELETE",
                        "OPTIONS"
                )
        );

        configuration.setAllowedHeaders(
                List.of("*")
        );

        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration(
                "/**",
                configuration
        );

        return source;
    }

    // ============================================================
    // SECURITY FILTER CHAIN
    // ============================================================

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http

            // Disable CSRF for stateless JWT authentication.
            .csrf(csrf -> csrf.disable())

            // Enable CORS.
            .cors(cors ->
                    cors.configurationSource(
                            corsConfigurationSource()
                    )
            )

            // Use stateless authentication.
            .sessionManagement(session ->
                    session.sessionCreationPolicy(
                            SessionCreationPolicy.STATELESS
                    )
            )

            // ====================================================
            // AUTHORIZATION RULES
            // ====================================================

            .authorizeHttpRequests(auth -> auth

                // Allow Spring Boot error handling.
                .requestMatchers("/error").permitAll()

                // Public login and registration.
                .requestMatchers(
                        "/api/auth/**",
                        "/api/users/register"
                ).permitAll()

                // Public services and public reviews.
                .requestMatchers(
                        "/api/reviews/public",
                        "/api/services",
                        "/api/services/**"
                ).permitAll()

                // Admin-only APIs.
                .requestMatchers(
                        "/api/admin/**"
                ).hasRole("ADMIN")

                // Authenticated users can view their own profile.
                .requestMatchers(
                        "/api/users/me"
                ).authenticated()

                // Admin-only user management.
                .requestMatchers(
                        "/api/users",
                        "/api/users/role/**",
                        "/api/users/*"
                ).hasRole("ADMIN")

                // Booking, address, review, complaint and payment APIs.
                .requestMatchers(
                        "/api/bookings",
                        "/api/bookings/**",
                        "/api/addresses",
                        "/api/addresses/**",
                        "/api/reviews/**",
                        "/api/complaints/**",
                        "/api/payments/**"
                ).hasAnyRole(
                        "CUSTOMER",
                        "CLEANER",
                        "ADMIN"
                )

                // =================================================
                // CLEANER VERIFICATION — ADMIN ONLY
                // =================================================

                .requestMatchers(
                        HttpMethod.PUT,
                        "/api/cleaners/*/verification"
                ).hasRole("ADMIN")

                // =================================================
                // CLEANER PROFILES AND EARNINGS
                // =================================================

                .requestMatchers(
                        "/api/cleaners",
                        "/api/cleaners/**",
                        "/api/cleaner-earnings",
                        "/api/cleaner-earnings/**"
                ).hasAnyRole(
                        "CUSTOMER",
                        "CLEANER",
                        "ADMIN"
                )

                // All other endpoints require authentication.
                .anyRequest().authenticated()
            )

            // ====================================================
            // DISABLE DEFAULT LOGIN MECHANISMS
            // ====================================================

            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())

            // ====================================================
            // JWT AUTHENTICATION FILTER
            // ====================================================

            .addFilterBefore(
                    jwtAuthenticationFilter,
                    UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
