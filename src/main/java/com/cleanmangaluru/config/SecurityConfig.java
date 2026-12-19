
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

        configuration.setAllowedHeaders(List.of("*"));
        configuration.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source =
                new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/**", configuration);

        return source;
    }

    // ============================================================
    // SECURITY FILTER CHAIN
    // ============================================================

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http

            .csrf(csrf -> csrf.disable())

            .cors(cors ->
                    cors.configurationSource(
                            corsConfigurationSource()
                    )
            )

            .sessionManagement(session ->
                    session.sessionCreationPolicy(
                            SessionCreationPolicy.STATELESS
                    )
            )

            // ====================================================
            // AUTHORIZATION RULES
            // ====================================================

            .authorizeHttpRequests(auth -> auth

                .requestMatchers("/error").permitAll()

                // PUBLIC AUTHENTICATION

                .requestMatchers(
                        HttpMethod.POST,
                        "/api/auth/login",
                        "/api/users/register"
                ).permitAll()

                // PUBLIC READ-ONLY ENDPOINTS

                .requestMatchers(
                        HttpMethod.GET,
                        "/api/reviews/public",
                        "/api/services",
                        "/api/services/*"
                ).permitAll()

                // ADMIN APIs

                .requestMatchers(
                        "/api/admin/**"
                ).hasRole("ADMIN")

                // USER PROFILE

                .requestMatchers(
                        HttpMethod.GET,
                        "/api/users/me"
                ).authenticated()

                // ADMIN USER MANAGEMENT

                .requestMatchers(
                        "/api/users",
                        "/api/users/role/**",
                        "/api/users/*"
                ).hasRole("ADMIN")

                // =================================================
                // PAYMENT AUTHORIZATION
                // =================================================

                .requestMatchers(
                        HttpMethod.GET,
                        "/api/payments",
                        "/api/payments/*",
                        "/api/payments/booking/*"
                ).hasAnyRole("CUSTOMER", "ADMIN")

                .requestMatchers(
                        HttpMethod.POST,
                        "/api/payments"
                ).hasRole("CUSTOMER")

                .requestMatchers(
                        HttpMethod.POST,
                        "/api/payments/booking/*/refund"
                ).hasAnyRole("CUSTOMER", "ADMIN")

                .requestMatchers(
                        HttpMethod.PUT,
                        "/api/payments/*/status",
                        "/api/payments/*/refund-status"
                ).hasRole("ADMIN")

                // Local-only payment simulation.
                // Also protected by the local controller/service profile.

                .requestMatchers(
                        HttpMethod.PUT,
                        "/api/payments/*/simulate-success"
                ).hasAnyRole("CUSTOMER", "ADMIN")

                .requestMatchers(
                        "/api/payments/**"
                ).denyAll()

                // =================================================
                // NOTIFICATION AUTHORIZATION
                // =================================================

                .requestMatchers(
                        HttpMethod.GET,
                        "/api/notifications",
                        "/api/notifications/unread"
                ).hasAnyRole(
                        "CUSTOMER",
                        "CLEANER",
                        "ADMIN"
                )

                .requestMatchers(
                        HttpMethod.PUT,
                        "/api/notifications/*/read"
                ).hasAnyRole(
                        "CUSTOMER",
                        "CLEANER",
                        "ADMIN"
                )

                // Deny other notification methods and routes.

                .requestMatchers(
                        "/api/notifications",
                        "/api/notifications/**"
                ).denyAll()

                // =================================================
                // BOOKING, ADDRESS, REVIEW AND COMPLAINT
                // =================================================

                .requestMatchers(
                        "/api/bookings",
                        "/api/bookings/**",
                        "/api/addresses",
                        "/api/addresses/**",
                        "/api/reviews/**",
                        "/api/complaints/**"
                ).hasAnyRole(
                        "CUSTOMER",
                        "CLEANER",
                        "ADMIN"
                )

                // =================================================
                // CLEANER VERIFICATION - ADMIN ONLY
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

                // =================================================
                // DEFAULT SECURITY RULE
                // =================================================

             // Deny every endpoint without an explicit authorization rule.
                .anyRequest().denyAll()
            )

            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())

            .addFilterBefore(
                    jwtAuthenticationFilter,
                    UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
