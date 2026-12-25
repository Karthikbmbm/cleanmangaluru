package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.BookingRequest;
import com.cleanmangaluru.dto.BookingStatusUpdateRequest;
import com.cleanmangaluru.dto.CleanerAssignmentRequest;

import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.BookingStatusHistory;
import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.User;

import com.cleanmangaluru.exception.ResourceNotFoundException;

import com.cleanmangaluru.repository.AddressRepository;
import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.BookingStatusHistoryRepository;
import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.ServiceRepository;
import com.cleanmangaluru.repository.UserRepository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final ServiceRepository serviceRepository;
    private final AddressRepository addressRepository;
    private final BookingStatusHistoryRepository bookingStatusHistoryRepository;
    private final CleanerProfileRepository cleanerProfileRepository;
    private final NotificationService notificationService;
    private final PaymentService paymentService;

    public BookingService(
            BookingRepository bookingRepository,
            UserRepository userRepository,
            ServiceRepository serviceRepository,
            AddressRepository addressRepository,
            BookingStatusHistoryRepository bookingStatusHistoryRepository,
            CleanerProfileRepository cleanerProfileRepository,
            NotificationService notificationService,
            PaymentService paymentService) {

        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.serviceRepository = serviceRepository;
        this.addressRepository = addressRepository;
        this.bookingStatusHistoryRepository = bookingStatusHistoryRepository;
        this.cleanerProfileRepository = cleanerProfileRepository;
        this.notificationService = notificationService;
        this.paymentService = paymentService;
    }

    // ============================================================
    // EXISTING GENERAL METHODS
    // ============================================================

    public List<Booking> getAllBookings() {
        return bookingRepository.findAll();
    }

    public Optional<Booking> getBookingById(Long bookingId) {
        return bookingRepository.findById(bookingId);
    }

    public List<Booking> getBookingsByCustomerId(Long customerId) {

        if (!userRepository.existsById(customerId)) {
            throw new ResourceNotFoundException(
                    "Customer does not exist");
        }

        return bookingRepository.findByCustomerId(customerId);
    }

    public List<Booking> getBookingsByCleanerId(Long cleanerId) {

        if (!cleanerProfileRepository.existsById(cleanerId)) {
            throw new ResourceNotFoundException(
                    "Cleaner profile does not exist");
        }

        return bookingRepository.findByCleanerId(cleanerId);
    }

    // ============================================================
    // GET BOOKINGS FOR LOGGED-IN USER
    // ============================================================

    public List<Booking> getBookingsForLoggedInUser(String email) {

        User user = getUserByEmail(email);

        if ("ADMIN".equals(user.getRole())) {
            return bookingRepository.findAll();
        }

        if ("CUSTOMER".equals(user.getRole())) {
            return bookingRepository.findByCustomerId(user.getUserId());
        }

        if ("CLEANER".equals(user.getRole())) {

            CleanerProfile profile =
                    getCleanerProfileByUserId(user.getUserId());

            return bookingRepository.findByCleanerId(
                    profile.getCleanerId());
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Invalid user role");
    }

    // ============================================================
    // CUSTOMER BOOKINGS
    // ============================================================

    public List<Booking> getBookingsByCustomerIdForLoggedInUser(
            Long customerId,
            String email) {

        User user = getUserByEmail(email);

        if ("ADMIN".equals(user.getRole())) {
            return getBookingsByCustomerId(customerId);
        }

        if (!"CUSTOMER".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only customers can access customer bookings");
        }

        if (!user.getUserId().equals(customerId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can access only your own bookings");
        }

        return bookingRepository.findByCustomerId(customerId);
    }

    // ============================================================
    // CLEANER BOOKINGS
    // ============================================================

    public List<Booking> getBookingsByCleanerIdForLoggedInUser(
            Long cleanerId,
            String email) {

        User user = getUserByEmail(email);

        if ("ADMIN".equals(user.getRole())) {
            return getBookingsByCleanerId(cleanerId);
        }

        if (!"CLEANER".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only cleaners can access cleaner bookings");
        }

        CleanerProfile profile =
                getCleanerProfileByUserId(user.getUserId());

        if (!profile.getCleanerId().equals(cleanerId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can access only your own cleaner bookings");
        }

        return bookingRepository.findByCleanerId(cleanerId);
    }

    // ============================================================
    // SINGLE BOOKING
    // ============================================================

    public Optional<Booking> getBookingByIdForLoggedInUser(
            Long bookingId,
            String email) {

        User user = getUserByEmail(email);

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        if ("ADMIN".equals(user.getRole())) {
            return Optional.of(booking);
        }

        if ("CUSTOMER".equals(user.getRole())) {

            if (!booking.getCustomerId().equals(user.getUserId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can access only your own booking");
            }

            return Optional.of(booking);
        }

        if ("CLEANER".equals(user.getRole())) {

            CleanerProfile profile =
                    getCleanerProfileByUserId(user.getUserId());

            if (booking.getCleanerId() == null
                    || !booking.getCleanerId().equals(
                            profile.getCleanerId())) {

                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can access only your assigned bookings");
            }

            return Optional.of(booking);
        }

        throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "Invalid user role");
    }

    // ============================================================
    // BOOKING HISTORY
    // ============================================================

    public List<BookingStatusHistory> getBookingHistoryForLoggedInUser(
            Long bookingId,
            String email) {

        getBookingByIdForLoggedInUser(bookingId, email);

        return bookingStatusHistoryRepository.findByBookingId(bookingId);
    }

    // ============================================================
    // CREATE BOOKING WITH CUSTOMER LOCKING
    // ============================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Booking createBooking(BookingRequest request) {

        // Lock the customer row before checking existing bookings.
        User customer = userRepository.findByUserIdForUpdate(
                        request.getCustomerId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Customer does not exist"));

        if (!"CUSTOMER".equals(customer.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Selected user is not a customer");
        }

        // Prevent bookings for inactive customer accounts.
        if (!Boolean.TRUE.equals(customer.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot create bookings for an inactive customer");
        }

        com.cleanmangaluru.entity.Service service =
                serviceRepository.findById(request.getServiceId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Service does not exist"));

        if (!Boolean.TRUE.equals(service.getActive())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "This service is currently unavailable");
        }

        if (!addressRepository.existsById(request.getAddressId())) {
            throw new ResourceNotFoundException(
                    "Address does not exist");
        }

        if (!addressRepository.existsByAddressIdAndUserId(
                request.getAddressId(),
                request.getCustomerId())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Address does not belong to the selected customer");
        }

        if (request.getBookingDate().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Booking date cannot be in the past");
        }

        BigDecimal databasePrice = service.getBasePrice();

        if (databasePrice == null
                || databasePrice.compareTo(BigDecimal.ZERO) <= 0) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Service price is invalid");
        }

        // Customer row remains locked during this conflict check.
        checkCustomerBookingConflict(
                request.getCustomerId(),
                request.getServiceId(),
                request.getBookingDate(),
                request.getBookingTime());

        Booking booking = new Booking();

        booking.setBookingNumber(
                "BK-" + UUID.randomUUID()
                        .toString()
                        .substring(0, 8)
                        .toUpperCase());

        booking.setCustomerId(request.getCustomerId());
        booking.setServiceId(request.getServiceId());
        booking.setAddressId(request.getAddressId());
        booking.setBookingDate(request.getBookingDate());
        booking.setBookingTime(request.getBookingTime());

        // Never trust the frontend price.
        booking.setServicePrice(databasePrice);

        booking.setCustomerNotes(request.getCustomerNotes());
        booking.setBookingStatus("PENDING");

        Booking savedBooking = bookingRepository.save(booking);

        BookingStatusHistory history = new BookingStatusHistory();

        history.setBookingId(savedBooking.getBookingId());
        history.setOldStatus(null);
        history.setNewStatus("PENDING");
        history.setChangedBy(request.getCustomerId());

        bookingStatusHistoryRepository.save(history);

        notificationService.createNotification(
                savedBooking.getCustomerId(),
                "Booking Created",
                "Your booking "
                        + savedBooking.getBookingNumber()
                        + " has been created successfully.",
                "BOOKING_CREATED",
                savedBooking.getBookingId());

        autoAssignBestCleaner(savedBooking);

        return bookingRepository.findById(savedBooking.getBookingId())
                .orElse(savedBooking);
    }

    // ============================================================
    // AUTOMATIC CLEANER ASSIGNMENT WITH LOCKING
    // ============================================================

    private void autoAssignBestCleaner(Booking booking) {

        List<CleanerProfile> candidates =
                cleanerProfileRepository.findByVerificationStatusAndAvailable(
                        "VERIFIED", true);

        candidates.sort(
                Comparator.comparing(
                        CleanerProfile::getRating,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(
                        CleanerProfile::getTotalJobsCompleted,
                        Comparator.nullsLast(Comparator.reverseOrder())));

        for (CleanerProfile candidate : candidates) {

            Optional<CleanerProfile> lockedCleaner =
                    cleanerProfileRepository.findByCleanerIdForUpdate(
                            candidate.getCleanerId());

            if (lockedCleaner.isEmpty()) {
                continue;
            }

            CleanerProfile cleaner = lockedCleaner.get();

            // Recheck availability and verification after acquiring lock.
            if (!Boolean.TRUE.equals(cleaner.getAvailable())
                    || !"VERIFIED".equals(cleaner.getVerificationStatus())) {
                continue;
            }

            // Cleaner must have an associated user account.
            if (cleaner.getUserId() == null) {
                continue;
            }

            User cleanerUser = userRepository.findById(
                    cleaner.getUserId()).orElse(null);

            // Skip missing, inactive or incorrectly assigned accounts.
            if (cleanerUser == null
                    || !Boolean.TRUE.equals(cleanerUser.getActive())
                    || !"CLEANER".equals(cleanerUser.getRole())) {
                continue;
            }

            if (hasCleanerBookingConflict(
                    cleaner.getCleanerId(),
                    booking.getBookingDate(),
                    booking.getBookingTime(),
                    booking.getServiceId())) {
                continue;
            }

            booking.setCleanerId(cleaner.getCleanerId());

            Booking assignedBooking = bookingRepository.save(booking);

            notificationService.createNotification(
                    assignedBooking.getCustomerId(),
                    "Cleaner Assigned",
                    "A cleaner has been automatically assigned to your booking "
                            + assignedBooking.getBookingNumber() + ".",
                    "CLEANER_ASSIGNED",
                    assignedBooking.getBookingId());

            notificationService.createNotification(
                    cleaner.getUserId(),
                    "New Booking Assigned",
                    "Booking " + assignedBooking.getBookingNumber()
                            + " has been automatically assigned to you.",
                    "BOOKING_ASSIGNED",
                    assignedBooking.getBookingId());

            return;
        }
    }

    // ============================================================
    // SECURE BOOKING CREATION
    // ============================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Booking createBookingForLoggedInUser(
            BookingRequest request,
            String email) {

        User user = getUserByEmail(email);

        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(request.getCustomerId())) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can create a booking only for yourself");
            }

        } else if (!"ADMIN".equals(user.getRole())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only customers and admins can create bookings");
        }

        return createBooking(request);
    }

    // ============================================================
    // CANCEL BOOKING
    // ============================================================

    @Transactional
    public Booking cancelBooking(Long bookingId, Long customerId) {

        // Lock booking to prevent simultaneous cancellation/status updates.
        Booking booking = bookingRepository.findByBookingIdForUpdate(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        if (!booking.getCustomerId().equals(customerId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Booking does not belong to the selected customer");
        }

        String currentStatus = booking.getBookingStatus();

        if (!"PENDING".equals(currentStatus)
                && !"ACCEPTED".equals(currentStatus)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only pending or accepted bookings can be cancelled. "
                            + "In-progress or completed bookings cannot be cancelled.");
        }

        String oldStatus = currentStatus;

        booking.setBookingStatus("CANCELLED");

        if (booking.getCleanerId() != null) {

            CleanerProfile profile = cleanerProfileRepository.findById(
                    booking.getCleanerId()).orElse(null);

            if (profile != null
                    && "VERIFIED".equals(profile.getVerificationStatus())) {

                notificationService.createNotification(
                        profile.getUserId(),
                        "Booking Cancelled",
                        "Booking " + booking.getBookingNumber()
                                + " has been cancelled.",
                        "BOOKING_CANCELLED",
                        booking.getBookingId());
            }
        }

        Booking savedBooking = bookingRepository.save(booking);

        BookingStatusHistory history = new BookingStatusHistory();

        history.setBookingId(savedBooking.getBookingId());
        history.setOldStatus(oldStatus);
        history.setNewStatus("CANCELLED");
        history.setChangedBy(customerId);

        bookingStatusHistoryRepository.save(history);

        notificationService.createNotification(
                savedBooking.getCustomerId(),
                "Booking Cancelled",
                "Your booking "
                        + savedBooking.getBookingNumber()
                        + " has been cancelled successfully.",
                "BOOKING_CANCELLED",
                savedBooking.getBookingId());

        return savedBooking;
    }

    // ============================================================
    // SECURE BOOKING CANCELLATION
    // ============================================================

    @Transactional
    public Booking cancelBookingForLoggedInUser(
            Long bookingId,
            Long customerId,
            String email) {

        User user = getUserByEmail(email);

        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(customerId)) {
                throw new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "You can cancel only your own booking");
            }

        } else if (!"ADMIN".equals(user.getRole())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only customers and admins can cancel bookings");
        }

        return cancelBooking(bookingId, customerId);
    }

    // ============================================================
    // MANUAL CLEANER ASSIGNMENT WITH LOCKING
    // ============================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Booking assignCleaner(
            Long bookingId,
            CleanerAssignmentRequest request) {

        // Lock booking row to prevent two admins assigning simultaneously.
        Booking booking = bookingRepository.findByBookingIdForUpdate(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        if (!"PENDING".equals(booking.getBookingStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A cleaner can only be assigned to a pending booking");
        }

        // Do not overwrite an existing cleaner assignment.
        if (booking.getCleanerId() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A cleaner is already assigned to this booking");
        }

        CleanerProfile profile =
                cleanerProfileRepository.findByCleanerIdForUpdate(
                        request.getCleanerId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"));

        // Validate the user account linked to the cleaner profile.
        User cleanerUser = userRepository.findById(profile.getUserId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "User associated with cleaner profile does not exist"));

        if (!Boolean.TRUE.equals(cleanerUser.getActive())
                || !"CLEANER".equals(cleanerUser.getRole())) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cleaner account is inactive or not eligible for assignment");
        }

        if (!Boolean.TRUE.equals(profile.getAvailable())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cleaner is currently unavailable");
        }

        if (!"VERIFIED".equals(profile.getVerificationStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Cleaner is not verified");
        }

        checkCleanerBookingConflict(
                profile.getCleanerId(),
                booking.getBookingDate(),
                booking.getBookingTime(),
                booking.getServiceId());

        booking.setCleanerId(profile.getCleanerId());

        Booking savedBooking = bookingRepository.save(booking);

        notificationService.createNotification(
                savedBooking.getCustomerId(),
                "Cleaner Assigned",
                "A cleaner has been assigned to your booking "
                        + savedBooking.getBookingNumber() + ".",
                "CLEANER_ASSIGNED",
                savedBooking.getBookingId());

        notificationService.createNotification(
                profile.getUserId(),
                "New Booking Assigned",
                "Booking "
                        + savedBooking.getBookingNumber()
                        + " has been assigned to you.",
                "BOOKING_ASSIGNED",
                savedBooking.getBookingId());

        return savedBooking;
    }

    // ============================================================
    // SECURE CLEANER ASSIGNMENT
    // ============================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public Booking assignCleanerForLoggedInUser(
            Long bookingId,
            CleanerAssignmentRequest request,
            String email) {

        User user = getUserByEmail(email);

        if (!"ADMIN".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only admins can assign cleaners");
        }

        return assignCleaner(bookingId, request);
    }

    // ============================================================
    // UPDATE BOOKING STATUS
    // ============================================================

    @Transactional
    public Booking updateBookingStatus(
            Long bookingId,
            Long cleanerId,
            BookingStatusUpdateRequest request) {

        // Lock booking row to prevent duplicate status transitions.
        Booking booking = bookingRepository.findByBookingIdForUpdate(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        if (booking.getCleanerId() == null
                || !cleanerId.equals(booking.getCleanerId())) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "This booking is not assigned to the selected cleaner");
        }

        String oldStatus = booking.getBookingStatus();
        String newStatus = request.getBookingStatus();

        boolean validTransition =
                ("PENDING".equals(oldStatus)
                        && "ACCEPTED".equals(newStatus))
                || ("ACCEPTED".equals(oldStatus)
                        && "IN_PROGRESS".equals(newStatus))
                || ("IN_PROGRESS".equals(oldStatus)
                        && "COMPLETED".equals(newStatus));

        if (!validTransition) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid booking status transition: "
                            + oldStatus + " to " + newStatus);
        }

        booking.setBookingStatus(newStatus);

        Booking savedBooking = bookingRepository.save(booking);

        CleanerProfile profile =
                cleanerProfileRepository.findById(cleanerId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"));

        if ("ACCEPTED".equals(newStatus)) {

            notificationService.createNotification(
                    savedBooking.getCustomerId(),
                    "Booking Accepted",
                    "Your booking "
                            + savedBooking.getBookingNumber()
                            + " has been accepted by the cleaner.",
                    "BOOKING_ACCEPTED",
                    savedBooking.getBookingId());

            notificationService.createNotification(
                    profile.getUserId(),
                    "Booking Accepted",
                    "You accepted booking "
                            + savedBooking.getBookingNumber() + ".",
                    "BOOKING_ACCEPTED_CLEANER",
                    savedBooking.getBookingId());
        }

        if ("IN_PROGRESS".equals(newStatus)) {

            notificationService.createNotification(
                    profile.getUserId(),
                    "Cleaning Started",
                    "You started cleaning for booking "
                            + savedBooking.getBookingNumber() + ".",
                    "CLEANING_STARTED",
                    savedBooking.getBookingId());

            notificationService.createNotification(
                    savedBooking.getCustomerId(),
                    "Cleaning Started",
                    "Cleaning has started for booking "
                            + savedBooking.getBookingNumber() + ".",
                    "CLEANING_STARTED",
                    savedBooking.getBookingId());
        }

        if ("COMPLETED".equals(newStatus)) {

            Integer currentJobs = profile.getTotalJobsCompleted();

            if (currentJobs == null) {
                currentJobs = 0;
            }

            profile.setTotalJobsCompleted(currentJobs + 1);

            paymentService.createEarningIfEligible(
                    savedBooking.getBookingId());

            notificationService.createNotification(
                    profile.getUserId(),
                    "Booking Completed",
                    "Booking "
                            + savedBooking.getBookingNumber()
                            + " has been completed successfully.",
                    "BOOKING_COMPLETED",
                    savedBooking.getBookingId());

            notificationService.createNotification(
                    savedBooking.getCustomerId(),
                    "Booking Completed",
                    "Your booking "
                            + savedBooking.getBookingNumber()
                            + " has been completed successfully.",
                    "BOOKING_COMPLETED",
                    savedBooking.getBookingId());
        }

        BookingStatusHistory history = new BookingStatusHistory();

        history.setBookingId(savedBooking.getBookingId());
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(profile.getUserId());

        bookingStatusHistoryRepository.save(history);

        return savedBooking;
    }

    // ============================================================
    // SECURE BOOKING STATUS UPDATE
    // ============================================================

    @Transactional
    public Booking updateBookingStatusForLoggedInUser(
            Long bookingId,
            Long cleanerId,
            BookingStatusUpdateRequest request,
            String email) {

        User user = getUserByEmail(email);

        if (!"CLEANER".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only cleaners can update booking status");
        }

        CleanerProfile profile =
                getCleanerProfileByUserId(user.getUserId());

        if (!profile.getCleanerId().equals(cleanerId)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can update only your own assigned bookings");
        }

        return updateBookingStatus(
                bookingId,
                cleanerId,
                request);
    }

    // ============================================================
    // CUSTOMER BOOKING CONFLICT CHECK
    // ============================================================

    private void checkCustomerBookingConflict(
            Long customerId,
            Long serviceId,
            LocalDate bookingDate,
            LocalTime bookingTime) {

        List<Booking> bookings =
                bookingRepository.findByCustomerIdAndBookingDate(
                        customerId,
                        bookingDate);

        int newDuration = getServiceDurationMinutes(serviceId);

        LocalTime newEnd = bookingTime.plusMinutes(newDuration);

        for (Booking existingBooking : bookings) {

            if (isInactiveBooking(existingBooking)) {
                continue;
            }

            int existingDuration =
                    getServiceDurationMinutes(
                            existingBooking.getServiceId());

            LocalTime existingStart = existingBooking.getBookingTime();

            LocalTime existingEnd =
                    existingStart.plusMinutes(existingDuration);

            if (timesOverlap(
                    bookingTime,
                    newEnd,
                    existingStart,
                    existingEnd)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "You already have a booking during this time. "
                                + "Please choose another time.");
            }
        }
    }

    // ============================================================
    // CLEANER BOOKING CONFLICT CHECK
    // ============================================================

    private void checkCleanerBookingConflict(
            Long cleanerId,
            LocalDate bookingDate,
            LocalTime bookingTime,
            Long serviceId) {

        List<Booking> bookings =
                bookingRepository.findByCleanerIdAndBookingDate(
                        cleanerId,
                        bookingDate);

        int newDuration = getServiceDurationMinutes(serviceId);

        LocalTime newEnd = bookingTime.plusMinutes(newDuration);

        for (Booking existingBooking : bookings) {

            if (isInactiveBooking(existingBooking)) {
                continue;
            }

            int existingDuration =
                    getServiceDurationMinutes(
                            existingBooking.getServiceId());

            LocalTime existingStart = existingBooking.getBookingTime();

            LocalTime existingEnd =
                    existingStart.plusMinutes(existingDuration);

            if (timesOverlap(
                    bookingTime,
                    newEnd,
                    existingStart,
                    existingEnd)) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Cleaner already has another booking during this time.");
            }
        }
    }

    // ============================================================
    // SERVICE DURATION
    // ============================================================

    private int getServiceDurationMinutes(Long serviceId) {

        com.cleanmangaluru.entity.Service service =
                serviceRepository.findById(serviceId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Service does not exist"));

        Integer duration = service.getEstimatedDurationMinutes();

        if (duration == null || duration <= 0) {
            return 60;
        }

        return duration;
    }

    // ============================================================
    // TIME OVERLAP
    // ============================================================

    private boolean timesOverlap(
            LocalTime firstStart,
            LocalTime firstEnd,
            LocalTime secondStart,
            LocalTime secondEnd) {

        return firstStart.isBefore(secondEnd)
                && secondStart.isBefore(firstEnd);
    }

    // ============================================================
    // INACTIVE BOOKINGS
    // ============================================================

    private boolean isInactiveBooking(Booking booking) {

        String status = booking.getBookingStatus();

        return "CANCELLED".equals(status)
                || "COMPLETED".equals(status);
    }

    // ============================================================
    // HELPER METHODS
    // ============================================================

    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Logged-in user does not exist"));
    }

    private CleanerProfile getCleanerProfileByUserId(Long userId) {

        return cleanerProfileRepository.findByUserId(userId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Cleaner profile does not exist"));
    }

    // ============================================================
    // SMART CLEANER RECOMMENDATIONS (ADMIN ONLY)
    // ============================================================

    @Transactional(readOnly = true)
    public List<CleanerProfile> getRecommendedCleanersForLoggedInUser(
            Long bookingId,
            String email) {

        User user = getUserByEmail(email);

        if (!"ADMIN".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only admins can view cleaner recommendations");
        }

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        if (!"PENDING".equals(booking.getBookingStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Recommendations are available only for pending bookings");
        }

        List<CleanerProfile> candidates =
                cleanerProfileRepository.findByVerificationStatusAndAvailable(
                        "VERIFIED", true);

        List<CleanerProfile> recommended = new ArrayList<>();

        for (CleanerProfile cleaner : candidates) {

            // Exclude profiles with no associated user.
            if (cleaner.getUserId() == null) {
                continue;
            }

            // Recommendations should include only active cleaner accounts.
            User cleanerUser = userRepository.findById(
                    cleaner.getUserId()).orElse(null);

            if (cleanerUser == null
                    || !Boolean.TRUE.equals(cleanerUser.getActive())
                    || !"CLEANER".equals(cleanerUser.getRole())) {
                continue;
            }

            if (!hasCleanerBookingConflict(
                    cleaner.getCleanerId(),
                    booking.getBookingDate(),
                    booking.getBookingTime(),
                    booking.getServiceId())) {

                recommended.add(cleaner);
            }
        }

        recommended.sort(
                Comparator.comparing(
                        CleanerProfile::getRating,
                        Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(
                        CleanerProfile::getTotalJobsCompleted,
                        Comparator.nullsLast(Comparator.reverseOrder())));

        return recommended;
    }

    // ============================================================
    // CHECK CLEANER BOOKING CONFLICT
    // ============================================================

    private boolean hasCleanerBookingConflict(
            Long cleanerId,
            LocalDate bookingDate,
            LocalTime bookingTime,
            Long serviceId) {

        List<Booking> bookings =
                bookingRepository.findByCleanerIdAndBookingDate(
                        cleanerId,
                        bookingDate);

        int newDuration = getServiceDurationMinutes(serviceId);

        LocalTime newEnd = bookingTime.plusMinutes(newDuration);

        for (Booking existingBooking : bookings) {

            if (isInactiveBooking(existingBooking)) {
                continue;
            }

            int existingDuration =
                    getServiceDurationMinutes(
                            existingBooking.getServiceId());

            LocalTime existingStart = existingBooking.getBookingTime();

            LocalTime existingEnd =
                    existingStart.plusMinutes(existingDuration);

            if (timesOverlap(
                    bookingTime,
                    newEnd,
                    existingStart,
                    existingEnd)) {

                return true;
            }
        }

        return false;
    }

    // ============================================================
    // RETRY AUTOMATIC ASSIGNMENT FOR UNASSIGNED BOOKINGS
    // ADMIN ONLY
    // ============================================================

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public int retryUnassignedBookingsForLoggedInUser(String email) {

        User user = getUserByEmail(email);

        if (!"ADMIN".equals(user.getRole())) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Only admins can retry cleaner assignments");
        }

        List<Booking> pendingBookings =
                bookingRepository
                        .findByBookingStatusAndCleanerIdIsNullOrderByBookingDateAscBookingTimeAsc(
                                "PENDING");

        int assignedCount = 0;

        for (Booking booking : pendingBookings) {

            autoAssignBestCleaner(booking);

            Booking updatedBooking =
                    bookingRepository.findById(booking.getBookingId())
                            .orElse(booking);

            if (updatedBooking.getCleanerId() != null) {
                assignedCount++;
            }
        }

        return assignedCount;
    }
}