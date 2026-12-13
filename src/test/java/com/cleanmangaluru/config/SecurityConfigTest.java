
package com.cleanmangaluru.config;

import java.util.UUID;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.cleanmangaluru.dto.RegisterRequest;
import com.cleanmangaluru.service.UserService;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(SecurityConfigTest.TestControllerConfiguration.class)
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserService userService;

    /*
     * Test-only controller configuration.
     */
    @TestConfiguration
    static class TestControllerConfiguration {

        @Bean
        TestController testController() {
            return new TestController();
        }
    }

    /*
     * Test-only endpoints.
     * No production controller is modified.
     */
    @RestController
    static class TestController {

        @GetMapping("/api/security-test/public")
        String publicEndpoint() {
            return "Public endpoint";
        }

        @GetMapping("/api/admin/security-test")
        String adminEndpoint() {
            return "Admin endpoint";
        }

        @GetMapping("/api/bookings/security-test")
        String bookingEndpoint() {
            return "Booking endpoint";
        }
    }

    /*
     * TEST 1:
     * Unauthenticated users cannot access admin endpoints.
     */
    @Test
    void unauthenticatedUserCannotAccessAdminEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/admin/security-test")
                        .with(anonymous())
        )
        .andExpect(status().isForbidden());
    }

    /*
     * TEST 2:
     * Customers cannot access admin endpoints.
     */
    @Test
    void customerCannotAccessAdminEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/admin/security-test")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isForbidden());
    }

    /*
     * TEST 3:
     * Cleaners cannot access admin endpoints.
     */
    @Test
    void cleanerCannotAccessAdminEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/admin/security-test")
                        .with(user("cleaner@test.com").roles("CLEANER"))
        )
        .andExpect(status().isForbidden());
    }

    /*
     * TEST 4:
     * Admins can access admin endpoints.
     */
    @Test
    void adminCanAccessAdminEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/admin/security-test")
                        .with(user("admin@test.com").roles("ADMIN"))
        )
        .andExpect(status().isOk());
    }

    /*
     * TEST 5:
     * Authenticated customers can access their own profile.
     * A real customer is created in the test database first.
     */
    @Test
    @Transactional
    void authenticatedCustomerCanAccessOwnProfileEndpoint() throws Exception {

        String email = "security-test-"
                + UUID.randomUUID()
                + "@example.com";

        RegisterRequest request = new RegisterRequest();

        request.setFullName("Security Test Customer");
        request.setEmail(email);
        request.setPassword("SecurityTest@123");
        request.setPhone("9999999999");

        // Save the customer in the test database.
        userService.registerUser(request);

        // Authenticate and access the actual profile endpoint.
        mockMvc.perform(
                get("/api/users/me")
                        .with(user(email).roles("CUSTOMER"))
        )
        .andExpect(status().isOk());
    }

    /*
     * TEST 6:
     * Authenticated customers can access booking endpoints.
     */
    @Test
    void customerCanAccessBookingEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/bookings/security-test")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isOk());
    }

    /*
     * TEST 7:
     * Authenticated cleaners can access booking endpoints.
     */
    @Test
    void cleanerCanAccessBookingEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/bookings/security-test")
                        .with(user("cleaner@test.com").roles("CLEANER"))
        )
        .andExpect(status().isOk());
    }
}
