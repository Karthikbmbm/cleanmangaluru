
package com.cleanmangaluru.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.test.context.ActiveProfiles;

import com.cleanmangaluru.exception.ResourceNotFoundException;
import org.springframework.jdbc.core.PreparedStatementCreator;

@SpringBootTest
@ActiveProfiles("test")
class PaymentConcurrencyIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PaymentService paymentService;

    private Long customerId;
    private Long serviceId;
    private Long addressId;
    private Long bookingId;

    private String customerEmail;

    private final BigDecimal paymentAmount =
            new BigDecimal("1250.00");

    @BeforeEach
    void createTestData() {

        String uniqueId =
                UUID.randomUUID().toString().replace("-", "");

        customerEmail =
                "payment-concurrency-" + uniqueId + "@example.test";

        customerId = insertAndGetId(
                """
                INSERT INTO users
                    (full_name, email, password, role, is_active)
                VALUES (?, ?, ?, ?, ?)
                """,
                "Concurrency Test Customer",
                customerEmail,
                "integration-test-password-hash",
                "CUSTOMER",
                true
        );

        serviceId = insertAndGetId(
                """
                INSERT INTO services
                    (service_name, description, base_price,
                     estimated_duration_minutes, is_active)
                VALUES (?, ?, ?, ?, ?)
                """,
                "Concurrency Test Service",
                "Integration test service",
                paymentAmount,
                120,
                true
        );

        addressId = insertAndGetId(
                """
                INSERT INTO addresses
                    (user_id, address_line, city)
                VALUES (?, ?, ?)
                """,
                customerId,
                "Integration Test Address " + uniqueId,
                "Mangaluru"
        );

        String bookingNumber =
                "CM-CONC-" + uniqueId;

        bookingId = insertAndGetId(
                """
                INSERT INTO bookings
                    (booking_number, customer_id, service_id,
                     address_id, booking_date, booking_time,
                     service_price, booking_status)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """,
                bookingNumber,
                customerId,
                serviceId,
                addressId,
                java.sql.Date.valueOf(LocalDate.now().plusDays(1)),
                Time.valueOf(LocalTime.NOON),
                paymentAmount,
                "CANCELLED"
        );

        jdbcTemplate.update(
                """
                INSERT INTO payments
                    (booking_id, amount, payment_method,
                     payment_status, paid_at, refund_status)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                bookingId,
                paymentAmount,
                "UPI",
                "SUCCESS",
                Timestamp.valueOf(java.time.LocalDateTime.now()),
                "NOT_REQUIRED"
        );
    }

    @AfterEach
    void cleanTestData() {

        if (bookingId != null) {
            jdbcTemplate.update(
                    "DELETE FROM payments WHERE booking_id = ?",
                    bookingId
            );

            jdbcTemplate.update(
                    "DELETE FROM bookings WHERE booking_id = ?",
                    bookingId
            );
        }

        if (addressId != null) {
            jdbcTemplate.update(
                    "DELETE FROM addresses WHERE address_id = ?",
                    addressId
            );
        }

        if (serviceId != null) {
            jdbcTemplate.update(
                    "DELETE FROM services WHERE service_id = ?",
                    serviceId
            );
        }

        if (customerId != null) {
            jdbcTemplate.update(
                    "DELETE FROM users WHERE user_id = ?",
                    customerId
            );
        }
    }

    @Test
    @Timeout(45)
    void concurrentRefundRequestsForSamePaymentOnlyAllowOneSuccess()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch ready =
                new CountDownLatch(2);

        CountDownLatch start =
                new CountDownLatch(1);

        Callable<Boolean> refundRequest = () -> {

            ready.countDown();

            if (!start.await(10, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Concurrent test start timed out"
                );
            }

            try {
                paymentService.prepareRefundForCancelledBooking(
                        bookingId,
                        customerEmail
                );

                return true;

            } catch (ResourceNotFoundException expected) {

                return false;
            }
        };

        try {

            Future<Boolean> firstRequest =
                    executor.submit(refundRequest);

            Future<Boolean> secondRequest =
                    executor.submit(refundRequest);

            assertTrue(
                    ready.await(10, TimeUnit.SECONDS),
                    "Both threads must be ready before starting"
            );

            // Release both requests together.
            start.countDown();

            boolean firstSucceeded =
                    firstRequest.get(30, TimeUnit.SECONDS);

            boolean secondSucceeded =
                    secondRequest.get(30, TimeUnit.SECONDS);

            int successCount =
                    (firstSucceeded ? 1 : 0)
                    + (secondSucceeded ? 1 : 0);

            // Exactly one request must succeed.
            assertEquals(
                    1,
                    successCount,
                    "Only one concurrent refund request should succeed"
            );

            // Verify the actual MySQL record.
            String refundStatus =
                    jdbcTemplate.queryForObject(
                            """
                            SELECT refund_status
                            FROM payments
                            WHERE booking_id = ?
                            """,
                            String.class,
                            bookingId
                    );

            BigDecimal refundAmount =
                    jdbcTemplate.queryForObject(
                            """
                            SELECT refund_amount
                            FROM payments
                            WHERE booking_id = ?
                            """,
                            BigDecimal.class,
                            bookingId
                    );

            Timestamp requestedAt =
                    jdbcTemplate.queryForObject(
                            """
                            SELECT refund_requested_at
                            FROM payments
                            WHERE booking_id = ?
                            """,
                            Timestamp.class,
                            bookingId
                    );

            Timestamp completedAt =
                    jdbcTemplate.queryForObject(
                            """
                            SELECT refund_completed_at
                            FROM payments
                            WHERE booking_id = ?
                            """,
                            Timestamp.class,
                            bookingId
                    );

            assertEquals("PENDING", refundStatus);

            assertEquals(paymentAmount, refundAmount);

            assertNotNull(requestedAt);

            assertNull(completedAt);

        } finally {

            start.countDown();

            executor.shutdownNow();
        }
    }

    private Long insertAndGetId(
            String sql,
            Object... parameters) {

        KeyHolder keyHolder = new GeneratedKeyHolder();

        PreparedStatementCreator creator = connection -> {

            var statement = connection.prepareStatement(
                    sql,
                    java.sql.Statement.RETURN_GENERATED_KEYS
            );

            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }

            return statement;
        };

        jdbcTemplate.update(creator, keyHolder);

        Number generatedId = keyHolder.getKey();

        if (generatedId == null) {
            throw new IllegalStateException(
                    "Database did not return a generated ID"
            );
        }

        return generatedId.longValue();
    }
}

