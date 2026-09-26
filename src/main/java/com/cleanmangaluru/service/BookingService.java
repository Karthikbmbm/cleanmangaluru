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

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@org.springframework.stereotype.Service
public class BookingService {

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final ServiceRepository serviceRepository;
    private final AddressRepository addressRepository;
    private final BookingStatusHistoryRepository bookingStatusHistoryRepository;
    private final CleanerProfileRepository cleanerProfileRepository;

    public BookingService(
            BookingRepository bookingRepository,
            UserRepository userRepository,
            ServiceRepository serviceRepository,
            AddressRepository addressRepository,
            BookingStatusHistoryRepository bookingStatusHistoryRepository,
            CleanerProfileRepository cleanerProfileRepository) {

        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.serviceRepository = serviceRepository;
        this.addressRepository = addressRepository;
        this.bookingStatusHistoryRepository = bookingStatusHistoryRepository;
        this.cleanerProfileRepository = cleanerProfileRepository;
    }

    // ============================================================
    // EXISTING METHODS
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
    // SECURE GET ALL BOOKINGS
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

            CleanerProfile cleanerProfile =
                    cleanerProfileRepository.findByUserId(user.getUserId())
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile does not exist"));

            return bookingRepository.findByCleanerId(
                    cleanerProfile.getCleanerId());
        }

        throw new ResourceNotFoundException(
                "Invalid user role");
    }

    // ============================================================
    // SECURE CUSTOMER BOOKINGS
    // ============================================================

    public List<Booking> getBookingsByCustomerIdForLoggedInUser(
            Long customerId,
            String email) {

        User user = getUserByEmail(email);

        if ("ADMIN".equals(user.getRole())) {
            return getBookingsByCustomerId(customerId);
        }

        if (!"CUSTOMER".equals(user.getRole())) {
            throw new ResourceNotFoundException(
                    "Only customers can access customer bookings");
        }

        if (!user.getUserId().equals(customerId)) {
            throw new ResourceNotFoundException(
                    "You can access only your own bookings");
        }

        return bookingRepository.findByCustomerId(customerId);
    }

    // ============================================================
    // SECURE CLEANER BOOKINGS
    // ============================================================

    public List<Booking> getBookingsByCleanerIdForLoggedInUser(
            Long cleanerId,
            String email) {

        User user = getUserByEmail(email);

        if ("ADMIN".equals(user.getRole())) {
            return getBookingsByCleanerId(cleanerId);
        }

        if (!"CLEANER".equals(user.getRole())) {
            throw new ResourceNotFoundException(
                    "Only cleaners can access cleaner bookings");
        }

        CleanerProfile cleanerProfile =
                cleanerProfileRepository.findByUserId(user.getUserId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"));

        if (!cleanerProfile.getCleanerId().equals(cleanerId)) {
            throw new ResourceNotFoundException(
                    "You can access only your own cleaner bookings");
        }

        return bookingRepository.findByCleanerId(cleanerId);
    }

    // ============================================================
    // SECURE SINGLE BOOKING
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
                throw new ResourceNotFoundException(
                        "You can access only your own booking");
            }

            return Optional.of(booking);
        }

        if ("CLEANER".equals(user.getRole())) {

            CleanerProfile cleanerProfile =
                    cleanerProfileRepository.findByUserId(user.getUserId())
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile does not exist"));

            if (booking.getCleanerId() == null ||
                    !booking.getCleanerId()
                            .equals(cleanerProfile.getCleanerId())) {

                throw new ResourceNotFoundException(
                        "You can access only your assigned bookings");
            }

            return Optional.of(booking);
        }

        throw new ResourceNotFoundException(
                "Invalid user role");
    }

    // ============================================================
    // SECURE BOOKING HISTORY
    // ============================================================

    public List<BookingStatusHistory> getBookingHistoryForLoggedInUser(
            Long bookingId,
            String email) {

        // First verify that the logged-in user can access the booking.
        getBookingByIdForLoggedInUser(bookingId, email);

        return bookingStatusHistoryRepository.findByBookingId(bookingId);
    }

    // ============================================================
    // EXISTING CREATE BOOKING
    // ============================================================

    public Booking createBooking(BookingRequest request) {

        if (!userRepository.existsById(request.getCustomerId())) {
            throw new ResourceNotFoundException(
                    "Customer does not exist");
        }

        if (!serviceRepository.existsById(request.getServiceId())) {
            throw new ResourceNotFoundException(
                    "Service does not exist");
        }

        if (!addressRepository.existsById(request.getAddressId())) {
            throw new ResourceNotFoundException(
                    "Address does not exist");
        }

        if (!addressRepository.existsByAddressIdAndUserId(
                request.getAddressId(),
                request.getCustomerId())) {

            throw new ResourceNotFoundException(
                    "Address does not belong to the selected customer");
        }

        if (request.getBookingDate().isBefore(LocalDate.now())) {
            throw new ResourceNotFoundException(
                    "Booking date cannot be in the past");
        }

        Booking booking = new Booking();

        booking.setBookingNumber(
                "BK-" + UUID.randomUUID()
                        .toString()
                        .substring(0, 8)
                        .toUpperCase()
        );

        booking.setCustomerId(request.getCustomerId());
        booking.setServiceId(request.getServiceId());
        booking.setAddressId(request.getAddressId());
        booking.setBookingDate(request.getBookingDate());
        booking.setBookingTime(request.getBookingTime());
        booking.setServicePrice(request.getServicePrice());
        booking.setCustomerNotes(request.getCustomerNotes());
        booking.setBookingStatus("PENDING");

        Booking savedBooking = bookingRepository.save(booking);

        BookingStatusHistory history =
                new BookingStatusHistory();

        history.setBookingId(savedBooking.getBookingId());
        history.setOldStatus(null);
        history.setNewStatus("PENDING");
        history.setChangedBy(request.getCustomerId());

        bookingStatusHistoryRepository.save(history);

        return savedBooking;
    }

    // ============================================================
    // SECURE CREATE BOOKING
    // ============================================================

    public Booking createBookingForLoggedInUser(
            BookingRequest request,
            String email) {

        User user = getUserByEmail(email);

        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(request.getCustomerId())) {
                throw new ResourceNotFoundException(
                        "You can create a booking only for yourself");
            }

        } else if (!"ADMIN".equals(user.getRole())) {

            throw new ResourceNotFoundException(
                    "Only customers and admins can create bookings");
        }

        return createBooking(request);
    }

    // ============================================================
    // EXISTING CANCEL BOOKING
    // ============================================================

    public Booking cancelBooking(
            Long bookingId,
            Long customerId) {

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        if (!booking.getCustomerId().equals(customerId)) {
            throw new ResourceNotFoundException(
                    "Booking does not belong to the selected customer");
        }

        if (!"PENDING".equals(booking.getBookingStatus())) {
            throw new ResourceNotFoundException(
                    "Only pending bookings can be cancelled");
        }

        String oldStatus = booking.getBookingStatus();

        booking.setBookingStatus("CANCELLED");

        Booking savedBooking =
                bookingRepository.save(booking);

        BookingStatusHistory history =
                new BookingStatusHistory();

        history.setBookingId(savedBooking.getBookingId());
        history.setOldStatus(oldStatus);
        history.setNewStatus("CANCELLED");
        history.setChangedBy(customerId);

        bookingStatusHistoryRepository.save(history);

        return savedBooking;
    }

    // ============================================================
    // SECURE CANCEL BOOKING
    // ============================================================

    public Booking cancelBookingForLoggedInUser(
            Long bookingId,
            Long customerId,
            String email) {

        User user = getUserByEmail(email);

        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(customerId)) {
                throw new ResourceNotFoundException(
                        "You can cancel only your own booking");
            }

        } else if (!"ADMIN".equals(user.getRole())) {

            throw new ResourceNotFoundException(
                    "Only customers and admins can cancel bookings");
        }

        return cancelBooking(bookingId, customerId);
    }

    // ============================================================
    // EXISTING ASSIGN CLEANER
    // ============================================================

    public Booking assignCleaner(
            Long bookingId,
            CleanerAssignmentRequest request) {

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        CleanerProfile cleanerProfile =
                cleanerProfileRepository
                        .findById(request.getCleanerId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"));

        if (!Boolean.TRUE.equals(
                cleanerProfile.getAvailable())) {

            throw new ResourceNotFoundException(
                    "Cleaner is currently unavailable");
        }

        if (!"VERIFIED".equals(
                cleanerProfile.getVerificationStatus())) {

            throw new ResourceNotFoundException(
                    "Cleaner is not verified");
        }

        booking.setCleanerId(
                cleanerProfile.getCleanerId());

        cleanerProfile.setAvailable(false);

        cleanerProfileRepository.save(cleanerProfile);

        return bookingRepository.save(booking);
    }

    // ============================================================
    // SECURE ASSIGN CLEANER
    // ============================================================

    public Booking assignCleanerForLoggedInUser(
            Long bookingId,
            CleanerAssignmentRequest request,
            String email) {

        User user = getUserByEmail(email);

        if (!"ADMIN".equals(user.getRole())) {
            throw new ResourceNotFoundException(
                    "Only admins can assign cleaners");
        }

        return assignCleaner(bookingId, request);
    }

    // ============================================================
    // EXISTING UPDATE BOOKING STATUS
    // ============================================================

    public Booking updateBookingStatus(
            Long bookingId,
            Long cleanerId,
            BookingStatusUpdateRequest request) {

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        if (!cleanerId.equals(booking.getCleanerId())) {
            throw new ResourceNotFoundException(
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
            throw new ResourceNotFoundException(
                    "Invalid booking status transition: "
                            + oldStatus + " to " + newStatus);
        }

        booking.setBookingStatus(newStatus);

        Booking savedBooking =
                bookingRepository.save(booking);

        if ("IN_PROGRESS".equals(oldStatus)
                && "COMPLETED".equals(newStatus)) {

            CleanerProfile cleanerProfile =
                    cleanerProfileRepository.findById(cleanerId)
                            .orElseThrow(() ->
                                    new ResourceNotFoundException(
                                            "Cleaner profile does not exist"));

            Integer currentJobs =
                    cleanerProfile.getTotalJobsCompleted();

            if (currentJobs == null) {
                currentJobs = 0;
            }

            cleanerProfile.setTotalJobsCompleted(
                    currentJobs + 1);

            cleanerProfile.setAvailable(true);

            cleanerProfileRepository.save(cleanerProfile);
        }

        BookingStatusHistory history =
                new BookingStatusHistory();

        history.setBookingId(savedBooking.getBookingId());
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(cleanerId);

        bookingStatusHistoryRepository.save(history);

        return savedBooking;
    }

    // ============================================================
    // SECURE UPDATE BOOKING STATUS
    // ============================================================

    public Booking updateBookingStatusForLoggedInUser(
            Long bookingId,
            Long cleanerId,
            BookingStatusUpdateRequest request,
            String email) {

        User user = getUserByEmail(email);

        if (!"CLEANER".equals(user.getRole())) {
            throw new ResourceNotFoundException(
                    "Only cleaners can update booking status");
        }

        CleanerProfile cleanerProfile =
                cleanerProfileRepository.findByUserId(user.getUserId())
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"));

        if (!cleanerProfile.getCleanerId().equals(cleanerId)) {
            throw new ResourceNotFoundException(
                    "You can update only your assigned bookings");
        }

        return updateBookingStatus(
                bookingId,
                cleanerId,
                request);
    }

    // ============================================================
    // HELPER METHOD
    // ============================================================

    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Logged-in user does not exist"));
    }
}