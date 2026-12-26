package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.BookingRequest;
import com.cleanmangaluru.dto.CleanerAssignmentRequest;
import com.cleanmangaluru.entity.Booking;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.jdbc.core.PreparedStatementCreator;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Statement;
import java.sql.Time;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentLinkedQueue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest
@ActiveProfiles("test")
class BookingConcurrencyIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private BookingService bookingService;

    private Long customerId;
    private Long secondCustomerId;
    private Long adminId;
    private Long cleanerUserId;

    private Long serviceId;
    private Long addressId;
    private Long secondAddressId;
    private Long cleanerId;

    private String customerEmail;
    private String secondCustomerEmail;
    private String adminEmail;
    private String uniqueId;

    private LocalDate bookingDate;

    private final BigDecimal servicePrice =
            new BigDecimal("1250.00");

    private final LocalTime bookingTime =
            LocalTime.of(10, 0);

    private final ConcurrentLinkedQueue<Long> testBookingIds =
            new ConcurrentLinkedQueue<>();

    private record Attempt(
            boolean succeeded,
            Integer statusCode) {
    }

    // ============================================================
    // CREATE TEST DATA
    // ============================================================

    @BeforeEach
    void createTestData() {

        uniqueId = UUID.randomUUID()
                .toString()
                .replace("-", "");

        bookingDate = LocalDate.now().plusDays(2);

        customerEmail =
                "booking-concurrency-customer-"
                        + uniqueId + "@example.test";

        secondCustomerEmail =
                "booking-concurrency-customer2-"
                        + uniqueId + "@example.test";

        adminEmail =
                "booking-concurrency-admin-"
                        + uniqueId + "@example.test";

        // Create first customer.
        customerId = insertUser(
                "Concurrency Customer",
                customerEmail,
                "CUSTOMER");

        // Create second customer.
        secondCustomerId = insertUser(
                "Concurrency Customer Two",
                secondCustomerEmail,
                "CUSTOMER");

        // Create admin account.
        adminId = insertUser(
                "Concurrency Admin",
                adminEmail,
                "ADMIN");

        // Create cleaner account.
        cleanerUserId = insertUser(
                "Concurrency Cleaner",
                "booking-concurrency-cleaner-"
                        + uniqueId + "@example.test",
                "CLEANER");

        // Create service.
        serviceId = insertAndGetId(
                """
                INSERT INTO services
                    (service_name, description, base_price,
                     estimated_duration_minutes, is_active)
                VALUES (?, ?, ?, ?, ?)
                """,
                "Concurrency Test Service",
                "Integration test cleaning service",
                servicePrice,
                120,
                true);

        // Create first customer address.
        addressId = insertAddress(
                customerId,
                "Concurrency Test Address One " + uniqueId);

        // Create second customer address.
        secondAddressId = insertAddress(
                secondCustomerId,
                "Concurrency Test Address Two " + uniqueId);

        // Create one verified and available cleaner.
        cleanerId = insertAndGetId(
                """
                INSERT INTO cleaner_profiles
                    (user_id, experience_years,
                     verification_status, rating,
                     total_jobs_completed, is_available)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                cleanerUserId,
                3,
                "VERIFIED",
                new BigDecimal("4.80"),
                10,
                true);
    }

    // ============================================================
    // CLEAN TEST DATA
    // ============================================================

    @AfterEach
    void cleanTestData() {

        // Delete dependent records before deleting bookings.
        for (Long bookingId : testBookingIds) {

            jdbcTemplate.update(
                    "DELETE FROM notifications WHERE related_booking_id = ?",
                    bookingId);

            jdbcTemplate.update(
                    "DELETE FROM booking_status_history WHERE booking_id = ?",
                    bookingId);

            jdbcTemplate.update(
                    "DELETE FROM cleaner_earnings WHERE booking_id = ?",
                    bookingId);

            jdbcTemplate.update(
                    "DELETE FROM reviews WHERE booking_id = ?",
                    bookingId);

            jdbcTemplate.update(
                    "DELETE FROM complaints WHERE booking_id = ?",
                    bookingId);

            jdbcTemplate.update(
                    "DELETE FROM payments WHERE booking_id = ?",
                    bookingId);

            jdbcTemplate.update(
                    "DELETE FROM bookings WHERE booking_id = ?",
                    bookingId);
        }

        if (addressId != null) {
            jdbcTemplate.update(
                    "DELETE FROM addresses WHERE address_id = ?",
                    addressId);
        }

        if (secondAddressId != null) {
            jdbcTemplate.update(
                    "DELETE FROM addresses WHERE address_id = ?",
                    secondAddressId);
        }

        if (cleanerId != null) {
            jdbcTemplate.update(
                    "DELETE FROM cleaner_profiles WHERE cleaner_id = ?",
                    cleanerId);
        }

        if (serviceId != null) {
            jdbcTemplate.update(
                    "DELETE FROM services WHERE service_id = ?",
                    serviceId);
        }

        if (customerId != null) {
            jdbcTemplate.update(
                    "DELETE FROM users WHERE user_id = ?",
                    customerId);
        }

        if (secondCustomerId != null) {
            jdbcTemplate.update(
                    "DELETE FROM users WHERE user_id = ?",
                    secondCustomerId);
        }

        if (adminId != null) {
            jdbcTemplate.update(
                    "DELETE FROM users WHERE user_id = ?",
                    adminId);
        }

        if (cleanerUserId != null) {
            jdbcTemplate.update(
                    "DELETE FROM users WHERE user_id = ?",
                    cleanerUserId);
        }
    }

    // ============================================================
    // TEST 1:
    // TWO SIMULTANEOUS BOOKINGS BY THE SAME CUSTOMER
    // ============================================================

    @Test
    @Timeout(60)
    void concurrentBookingsForSameCustomerShouldAllowOnlyOne()
            throws Exception {

        BookingRequest request = createBookingRequest(
                customerId,
                addressId,
                bookingTime);

        List<Attempt> results = runConcurrently(

                () -> attemptBooking(request),

                () -> attemptBooking(request)
        );

        long successCount = results.stream()
                .filter(Attempt::succeeded)
                .count();

        long conflictCount = results.stream()
                .filter(result ->
                        !result.succeeded()
                                && result.statusCode() != null
                                && result.statusCode() == HttpStatus.CONFLICT.value())
                .count();

        // Exactly one request should succeed.
        assertEquals(
                1,
                successCount,
                "Only one overlapping booking should succeed");

        // The other request should receive HTTP 409.
        assertEquals(
                1,
                conflictCount,
                "The competing booking should be rejected as a conflict");

        // Verify actual MySQL records.
        Integer bookingCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM bookings
                WHERE customer_id = ?
                  AND booking_date = ?
                """,
                Integer.class,
                customerId,
                java.sql.Date.valueOf(bookingDate));

        assertNotNull(bookingCount);

        assertEquals(
                1,
                bookingCount,
                "Only one booking should exist for the overlapping slot");
    }

    // ============================================================
    // TEST 2:
    // TWO BOOKINGS COMPETING FOR THE SAME CLEANER
    // ============================================================

    @Test
    @Timeout(60)
    void concurrentCleanerAssignmentsShouldPreventDoubleBooking()
            throws Exception {

        // Create two pending bookings for different customers.
        Long firstBookingId = insertBooking(
                customerId,
                addressId,
                "CONC-FIRST-" + uniqueId);

        Long secondBookingId = insertBooking(
                secondCustomerId,
                secondAddressId,
                "CONC-SECOND-" + uniqueId);

        testBookingIds.add(firstBookingId);
        testBookingIds.add(secondBookingId);

        CleanerAssignmentRequest request =
                new CleanerAssignmentRequest();

        request.setCleanerId(cleanerId);

        List<Attempt> results = runConcurrently(

                () -> attemptCleanerAssignment(
                        firstBookingId,
                        request),

                () -> attemptCleanerAssignment(
                        secondBookingId,
                        request)
        );

        long successCount = results.stream()
                .filter(Attempt::succeeded)
                .count();

        long conflictCount = results.stream()
                .filter(result ->
                        !result.succeeded()
                                && result.statusCode() != null
                                && result.statusCode() == HttpStatus.CONFLICT.value())
                .count();

        // Only one booking should receive the cleaner.
        assertEquals(
                1,
                successCount,
                "Only one concurrent cleaner assignment should succeed");

        assertEquals(
                1,
                conflictCount,
                "The second overlapping assignment should be rejected");

        // Verify actual MySQL assignments.
        Integer assignedCount = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM bookings
                WHERE cleaner_id = ?
                  AND booking_date = ?
                  AND booking_time = ?
                  AND booking_status = 'PENDING'
                """,
                Integer.class,
                cleanerId,
                java.sql.Date.valueOf(bookingDate),
                Time.valueOf(bookingTime));

        assertNotNull(assignedCount);

        assertEquals(
                1,
                assignedCount,
                "Cleaner must not be assigned to overlapping bookings");
    }

    // ============================================================
    // BOOKING ATTEMPT
    // ============================================================

    private Attempt attemptBooking(BookingRequest request) {

        try {

            Booking booking =
                    bookingService.createBookingForLoggedInUser(
                            request,
                            customerEmail);

            assertNotNull(booking.getBookingId());

            testBookingIds.add(booking.getBookingId());

            return new Attempt(true, null);

        } catch (ResponseStatusException exception) {

            return new Attempt(
                    false,
                    exception.getStatusCode().value());
        }
    }

    // ============================================================
    // CLEANER ASSIGNMENT ATTEMPT
    // ============================================================

    private Attempt attemptCleanerAssignment(
            Long bookingId,
            CleanerAssignmentRequest request) {

        try {

            Booking booking =
                    bookingService.assignCleanerForLoggedInUser(
                            bookingId,
                            request,
                            adminEmail);

            assertEquals(cleanerId, booking.getCleanerId());

            return new Attempt(true, null);

        } catch (ResponseStatusException exception) {

            return new Attempt(
                    false,
                    exception.getStatusCode().value());
        }
    }

    // ============================================================
    // RUN TWO OPERATIONS CONCURRENTLY
    // ============================================================

    private List<Attempt> runConcurrently(
            Callable<Attempt> firstOperation,
            Callable<Attempt> secondOperation)
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CountDownLatch ready =
                new CountDownLatch(2);

        CountDownLatch start =
                new CountDownLatch(1);

        Callable<Attempt> firstTask = () -> {

            ready.countDown();

            if (!start.await(15, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "First operation timed out while waiting to start");
            }

            return firstOperation.call();
        };

        Callable<Attempt> secondTask = () -> {

            ready.countDown();

            if (!start.await(15, TimeUnit.SECONDS)) {
                throw new IllegalStateException(
                        "Second operation timed out while waiting to start");
            }

            return secondOperation.call();
        };

        try {

            Future<Attempt> firstFuture =
                    executor.submit(firstTask);

            Future<Attempt> secondFuture =
                    executor.submit(secondTask);

            assertTrue(
                    ready.await(15, TimeUnit.SECONDS),
                    "Both operations must be ready before starting");

            // Release both operations together.
            start.countDown();

            Attempt firstResult =
                    firstFuture.get(40, TimeUnit.SECONDS);

            Attempt secondResult =
                    secondFuture.get(40, TimeUnit.SECONDS);

            List<Attempt> results = new ArrayList<>();

            results.add(firstResult);
            results.add(secondResult);

            return results;

        } finally {

            // Prevent worker threads from remaining blocked.
            start.countDown();

            executor.shutdownNow();

            executor.awaitTermination(
                    10,
                    TimeUnit.SECONDS);
        }
    }

    // ============================================================
    // CREATE BOOKING REQUEST
    // ============================================================

    private BookingRequest createBookingRequest(
            Long customerId,
            Long addressId,
            LocalTime time) {

        BookingRequest request = new BookingRequest();

        request.setCustomerId(customerId);
        request.setServiceId(serviceId);
        request.setAddressId(addressId);
        request.setBookingDate(bookingDate);
        request.setBookingTime(time);
        request.setCustomerNotes("Concurrency integration test");

        return request;
    }

    // ============================================================
    // INSERT TEST BOOKING
    // ============================================================

    private Long insertBooking(
            Long customerId,
            Long addressId,
            String bookingNumber) {

        return insertAndGetId(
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
                java.sql.Date.valueOf(bookingDate),
                Time.valueOf(bookingTime),
                servicePrice,
                "PENDING");
    }

    // ============================================================
    // INSERT USER
    // ============================================================

    private Long insertUser(
            String fullName,
            String email,
            String role) {

        return insertAndGetId(
                """
                INSERT INTO users
                    (full_name, email, password, role, is_active)
                VALUES (?, ?, ?, ?, ?)
                """,
                fullName,
                email,
                "integration-test-password-hash",
                role,
                true);
    }

    // ============================================================
    // INSERT ADDRESS
    // ============================================================

    private Long insertAddress(
            Long userId,
            String addressLine) {

        return insertAndGetId(
                """
                INSERT INTO addresses
                    (user_id, address_line, city)
                VALUES (?, ?, ?)
                """,
                userId,
                addressLine,
                "Mangaluru");
    }

    // ============================================================
    // INSERT AND GET GENERATED DATABASE ID
    // ============================================================

    private Long insertAndGetId(
            String sql,
            Object... parameters) {

        KeyHolder keyHolder = new GeneratedKeyHolder();

        PreparedStatementCreator creator = connection -> {

            var statement = connection.prepareStatement(
                    sql,
                    Statement.RETURN_GENERATED_KEYS);

            for (int i = 0; i < parameters.length; i++) {
                statement.setObject(i + 1, parameters[i]);
            }

            return statement;
        };

        jdbcTemplate.update(creator, keyHolder);

        Number generatedId = keyHolder.getKey();

        if (generatedId == null) {
            throw new IllegalStateException(
                    "Database did not return a generated ID");
        }

        return generatedId.longValue();
    }
}