package com.cleanmangaluru.config;

import java.util.List;
import java.util.UUID;

import com.cleanmangaluru.dto.PaymentRequest;
import com.cleanmangaluru.dto.PaymentStatusRequest;
import com.cleanmangaluru.dto.RegisterRequest;

import com.cleanmangaluru.entity.Notification;
import com.cleanmangaluru.entity.Payment;

import com.cleanmangaluru.service.NotificationService;
import com.cleanmangaluru.service.PaymentService;
import com.cleanmangaluru.service.ServiceService;
import com.cleanmangaluru.service.UserService;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import org.springframework.http.MediaType;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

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

    @MockitoBean
    private PaymentService paymentService;

    @MockitoBean
    private NotificationService notificationService;

    @MockitoBean
    private ServiceService serviceService;

    // ============================================================
    // TEST CONTROLLER CONFIGURATION
    // ============================================================

    @TestConfiguration
    static class TestControllerConfiguration {

        @Bean
        TestController testController() {
            return new TestController();
        }
    }

    // ============================================================
    // TEST-ONLY ENDPOINTS
    // ============================================================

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

        // Intentionally not configured in SecurityConfig.
        // The default-deny rule must block access.

        @GetMapping("/api/security-test/unmatched")
        String unmatchedEndpoint() {
            return "Unmatched endpoint";
        }
    }

    // ============================================================
    // ADMIN SECURITY TESTS
    // ============================================================

    @Test
    void unauthenticatedUserCannotAccessAdminEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/admin/security-test")
                        .with(anonymous())
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotAccessAdminEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/admin/security-test")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void cleanerCannotAccessAdminEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/admin/security-test")
                        .with(user("cleaner@test.com").roles("CLEANER"))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void adminCanAccessAdminEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/admin/security-test")
                        .with(user("admin@test.com").roles("ADMIN"))
        )
        .andExpect(status().isOk());
    }

    // ============================================================
    // CUSTOMER PROFILE TEST
    // ============================================================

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

        userService.registerUser(request);

        mockMvc.perform(
                get("/api/users/me")
                        .with(user(email).roles("CUSTOMER"))
        )
        .andExpect(status().isOk());
    }

    // ============================================================
    // BOOKING SECURITY TESTS
    // ============================================================

    @Test
    void customerCanAccessBookingEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/bookings/security-test")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void cleanerCanAccessBookingEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/bookings/security-test")
                        .with(user("cleaner@test.com").roles("CLEANER"))
        )
        .andExpect(status().isOk());
    }

    // ============================================================
    // PUBLIC SERVICE CATALOGUE SECURITY TESTS
    // ============================================================

    @Test
    void anonymousUserCanReadPublicServiceCatalogue() throws Exception {

        when(serviceService.getAllServices())
                .thenReturn(List.of());

        mockMvc.perform(
                get("/api/services")
                        .with(anonymous())
        )
        .andExpect(status().isOk());
    }

    @Test
    void customerCannotWriteToPublicServiceCatalogue() throws Exception {

        mockMvc.perform(
                post("/api/services")
                        .with(user("customer@test.com").roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
        )
        .andExpect(status().isForbidden());
    }

    // ============================================================
    // PAYMENT READ AUTHORIZATION TESTS
    // ============================================================

    @Test
    void customerCanAccessPaymentCollection() throws Exception {

        when(paymentService.getPaymentsForLoggedInUser(
                "customer@test.com"))
                .thenReturn(List.of());

        mockMvc.perform(
                get("/api/payments")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void adminCanAccessPaymentCollection() throws Exception {

        when(paymentService.getPaymentsForLoggedInUser(
                "admin@test.com"))
                .thenReturn(List.of());

        mockMvc.perform(
                get("/api/payments")
                        .with(user("admin@test.com").roles("ADMIN"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void cleanerCannotAccessPaymentCollection() throws Exception {

        mockMvc.perform(
                get("/api/payments")
                        .with(user("cleaner@test.com").roles("CLEANER"))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void unauthenticatedUserCannotAccessPaymentCollection() throws Exception {

        mockMvc.perform(
                get("/api/payments")
                        .with(anonymous())
        )
        .andExpect(status().isForbidden());
    }

    // ============================================================
    // CREATE PAYMENT AUTHORIZATION TESTS
    // ============================================================

    @Test
    void customerCanCreatePayment() throws Exception {

        when(paymentService.createPaymentForLoggedInUser(
                any(PaymentRequest.class),
                eq("customer@test.com")))
                .thenReturn(new Payment());

        mockMvc.perform(
                post("/api/payments")
                        .with(user("customer@test.com").roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "bookingId": 30,
                                    "amount": 1500.00,
                                    "paymentMethod": "UPI"
                                }
                                """)
        )
        .andExpect(status().isOk());
    }

    @Test
    void cleanerCannotCreatePayment() throws Exception {

        mockMvc.perform(
                post("/api/payments")
                        .with(user("cleaner@test.com").roles("CLEANER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotCreatePayment() throws Exception {

        mockMvc.perform(
                post("/api/payments")
                        .with(user("admin@test.com").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}")
        )
        .andExpect(status().isForbidden());
    }

    // ============================================================
    // PAYMENT STATUS AUTHORIZATION TESTS
    // ============================================================

    @Test
    void adminCanUpdatePaymentStatus() throws Exception {

        when(paymentService.updatePaymentStatusForLoggedInUser(
                eq(13L),
                any(PaymentStatusRequest.class),
                eq("admin@test.com")))
                .thenReturn(new Payment());

        mockMvc.perform(
                put("/api/payments/13/status")
                        .with(user("admin@test.com").roles("ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentStatus": "FAILED"
                                }
                                """)
        )
        .andExpect(status().isOk());
    }

    @Test
    void customerCannotUpdatePaymentStatus() throws Exception {

        mockMvc.perform(
                put("/api/payments/13/status")
                        .with(user("customer@test.com").roles("CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentStatus": "FAILED"
                                }
                                """)
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void cleanerCannotUpdatePaymentStatus() throws Exception {

        mockMvc.perform(
                put("/api/payments/13/status")
                        .with(user("cleaner@test.com").roles("CLEANER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "paymentStatus": "FAILED"
                                }
                                """)
        )
        .andExpect(status().isForbidden());
    }

    // ============================================================
    // REFUND STATUS AUTHORIZATION TESTS
    // ============================================================

    @Test
    void adminCanUpdateRefundStatus() throws Exception {

        when(paymentService.updateRefundTrackingStatus(
                13L,
                "PROCESSING",
                "admin@test.com"))
                .thenReturn(new Payment());

        mockMvc.perform(
                put("/api/payments/13/refund-status")
                        .param("status", "PROCESSING")
                        .with(user("admin@test.com").roles("ADMIN"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void customerCannotUpdateRefundStatus() throws Exception {

        mockMvc.perform(
                put("/api/payments/13/refund-status")
                        .param("status", "PROCESSING")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void cleanerCannotUpdateRefundStatus() throws Exception {

        mockMvc.perform(
                put("/api/payments/13/refund-status")
                        .param("status", "PROCESSING")
                        .with(user("cleaner@test.com").roles("CLEANER"))
        )
        .andExpect(status().isForbidden());
    }

    // ============================================================
    // REFUND REQUEST AUTHORIZATION TESTS
    // ============================================================

    @Test
    void customerCanRequestRefund() throws Exception {

        when(paymentService.prepareRefundForCancelledBooking(
                30L,
                "customer@test.com"))
                .thenReturn(new Payment());

        mockMvc.perform(
                post("/api/payments/booking/30/refund")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void cleanerCannotRequestRefund() throws Exception {

        mockMvc.perform(
                post("/api/payments/booking/30/refund")
                        .with(user("cleaner@test.com").roles("CLEANER"))
        )
        .andExpect(status().isForbidden());
    }

    // ============================================================
    // UNKNOWN PAYMENT ENDPOINT PROTECTION
    // ============================================================

    @Test
    void adminCannotAccessUnrecognizedPaymentEndpoint() throws Exception {

        mockMvc.perform(
                delete("/api/payments/13")
                        .with(user("admin@test.com").roles("ADMIN"))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void adminCannotUseOldPostSimulationEndpoint() throws Exception {

        mockMvc.perform(
                post("/api/payments/13/simulate-success")
                        .with(user("admin@test.com").roles("ADMIN"))
        )
        .andExpect(status().isForbidden());
    }

    // ============================================================
    // NOTIFICATION AUTHORIZATION TESTS
    // ============================================================

    @Test
    void customerCanReadOwnNotifications() throws Exception {

        when(notificationService.getMyNotifications("customer@test.com"))
                .thenReturn(List.of());

        mockMvc.perform(
                get("/api/notifications")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void cleanerCanReadOwnNotifications() throws Exception {

        when(notificationService.getMyNotifications("cleaner@test.com"))
                .thenReturn(List.of());

        mockMvc.perform(
                get("/api/notifications")
                        .with(user("cleaner@test.com").roles("CLEANER"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void adminCanReadOwnNotifications() throws Exception {

        when(notificationService.getMyNotifications("admin@test.com"))
                .thenReturn(List.of());

        mockMvc.perform(
                get("/api/notifications")
                        .with(user("admin@test.com").roles("ADMIN"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void customerCanReadOwnUnreadNotifications() throws Exception {

        when(notificationService.getMyUnreadNotifications("customer@test.com"))
                .thenReturn(List.of());

        mockMvc.perform(
                get("/api/notifications/unread")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void customerCanMarkOwnNotificationAsRead() throws Exception {

        when(notificationService.markAsRead(31L, "customer@test.com"))
                .thenReturn(new Notification());

        mockMvc.perform(
                put("/api/notifications/31/read")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void cleanerCanMarkOwnNotificationAsRead() throws Exception {

        when(notificationService.markAsRead(32L, "cleaner@test.com"))
                .thenReturn(new Notification());

        mockMvc.perform(
                put("/api/notifications/32/read")
                        .with(user("cleaner@test.com").roles("CLEANER"))
        )
        .andExpect(status().isOk());
    }

    @Test
    void unauthenticatedUserCannotReadNotifications() throws Exception {

        mockMvc.perform(
                get("/api/notifications")
                        .with(anonymous())
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void userWithoutApplicationRoleCannotReadNotifications() throws Exception {

        mockMvc.perform(
                get("/api/notifications")
                        .with(user("unknown@test.com").roles("USER"))
        )
        .andExpect(status().isForbidden());
    }

    @Test
    void notificationEndpointRejectsUnsupportedHttpMethod() throws Exception {

        mockMvc.perform(
                post("/api/notifications")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isForbidden());
    }

    // ============================================================
    // DEFAULT DENY SECURITY TEST
    // ============================================================

    @Test
    void authenticatedUserCannotAccessUnmatchedEndpoint() throws Exception {

        mockMvc.perform(
                get("/api/security-test/unmatched")
                        .with(user("customer@test.com").roles("CUSTOMER"))
        )
        .andExpect(status().isForbidden());
    }
}