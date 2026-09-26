package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.ComplaintRequest;
import com.cleanmangaluru.dto.ComplaintStatusRequest;
import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.Complaint;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.exception.ResourceNotFoundException;
import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.ComplaintRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ComplaintService {

    private final ComplaintRepository complaintRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final CleanerProfileRepository cleanerProfileRepository;

    public ComplaintService(
            ComplaintRepository complaintRepository,
            BookingRepository bookingRepository,
            UserRepository userRepository,
            CleanerProfileRepository cleanerProfileRepository) {

        this.complaintRepository = complaintRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.cleanerProfileRepository = cleanerProfileRepository;
    }

    // ============================================================
    // EXISTING METHODS
    // ============================================================

    public List<Complaint> getAllComplaints() {

        return complaintRepository.findAll();
    }

    public Optional<Complaint> getComplaintById(Long complaintId) {

        return complaintRepository.findById(complaintId);
    }

    public List<Complaint> getComplaintsByBookingId(Long bookingId) {

        if (!bookingRepository.existsById(bookingId)) {

            throw new ResourceNotFoundException(
                    "Booking does not exist");
        }

        return complaintRepository.findByBookingId(bookingId);
    }

    public List<Complaint> getComplaintsByCustomerId(Long customerId) {

        if (!userRepository.existsById(customerId)) {

            throw new ResourceNotFoundException(
                    "Customer does not exist");
        }

        return complaintRepository.findByCustomerId(customerId);
    }

    public List<Complaint> getComplaintsByCleanerId(Long cleanerId) {

        return complaintRepository.findByCleanerId(cleanerId);
    }

    public Complaint createComplaint(ComplaintRequest request) {

        Booking booking = bookingRepository.findById(
                request.getBookingId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        if (!userRepository.existsById(request.getCustomerId())) {

            throw new ResourceNotFoundException(
                    "Customer does not exist");
        }

        if (!booking.getCustomerId()
                .equals(request.getCustomerId())) {

            throw new ResourceNotFoundException(
                    "Booking does not belong to the selected customer");
        }

        if (booking.getCleanerId() == null) {

            throw new ResourceNotFoundException(
                    "No cleaner is assigned to this booking");
        }

        Complaint complaint = new Complaint();

        complaint.setBookingId(request.getBookingId());
        complaint.setCustomerId(request.getCustomerId());

        // Cleaner is automatically taken from booking
        complaint.setCleanerId(booking.getCleanerId());

        complaint.setComplaintType(request.getComplaintType());
        complaint.setDescription(request.getDescription());

        // New complaint starts with OPEN status
        complaint.setComplaintStatus("OPEN");

        complaint.setResolutionNotes(null);
        complaint.setCreatedAt(LocalDateTime.now());
        complaint.setResolvedBy(null);

        return complaintRepository.save(complaint);
    }

    public Complaint updateComplaintStatus(
            Long complaintId,
            ComplaintStatusRequest request) {

        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Complaint does not exist"));

        complaint.setComplaintStatus(
                request.getComplaintStatus());

        complaint.setResolutionNotes(
                request.getResolutionNotes());

        return complaintRepository.save(complaint);
    }

    // ============================================================
    // SECURE GET ALL COMPLAINTS
    // ============================================================

    public List<Complaint> getComplaintsForLoggedInUser(
            String email) {

        User user = getUserByEmail(email);

        // ADMIN can see all complaints
        if ("ADMIN".equals(user.getRole())) {

            return complaintRepository.findAll();
        }

        // CUSTOMER can see only their own complaints
        if ("CUSTOMER".equals(user.getRole())) {

            return complaintRepository.findByCustomerId(
                    user.getUserId());
        }

        // CLEANER can see complaints assigned to them
        if ("CLEANER".equals(user.getRole())) {

            Long cleanerId =
                    getCleanerIdForUser(user.getUserId());

            return complaintRepository.findByCleanerId(
                    cleanerId);
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access complaints");
    }

    // ============================================================
    // SECURE GET COMPLAINT BY ID
    // ============================================================

    public Complaint getComplaintByIdForLoggedInUser(
            Long complaintId,
            String email) {

        User user = getUserByEmail(email);

        Complaint complaint = complaintRepository.findById(complaintId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Complaint does not exist"));

        // ADMIN
        if ("ADMIN".equals(user.getRole())) {

            return complaint;
        }

        // CUSTOMER
        if ("CUSTOMER".equals(user.getRole())
                && complaint.getCustomerId()
                        .equals(user.getUserId())) {

            return complaint;
        }

        // CLEANER
        if ("CLEANER".equals(user.getRole())) {

            Long cleanerId =
                    getCleanerIdForUser(user.getUserId());

            if (complaint.getCleanerId()
                    .equals(cleanerId)) {

                return complaint;
            }
        }

        throw new ResourceNotFoundException(
                "You can access only your own complaints");
    }

    // ============================================================
    // SECURE GET BY BOOKING
    // ============================================================

    public List<Complaint> getComplaintsByBookingIdForLoggedInUser(
            Long bookingId,
            String email) {

        User user = getUserByEmail(email);

        if (!bookingRepository.existsById(bookingId)) {

            throw new ResourceNotFoundException(
                    "Booking does not exist");
        }

        List<Complaint> complaints =
                complaintRepository.findByBookingId(bookingId);

        // ADMIN can see all complaints for the booking
        if ("ADMIN".equals(user.getRole())) {

            return complaints;
        }

        // CUSTOMER can see complaints only if booking belongs to them
        if ("CUSTOMER".equals(user.getRole())) {

            Booking booking = bookingRepository.findById(bookingId)
                    .orElseThrow(() ->
                            new ResourceNotFoundException(
                                    "Booking does not exist"));

            if (!booking.getCustomerId()
                    .equals(user.getUserId())) {

                throw new ResourceNotFoundException(
                        "You can access complaints only for your own bookings");
            }

            return complaints;
        }

        // CLEANER can see complaints only for their assigned booking
        if ("CLEANER".equals(user.getRole())) {

            Long cleanerId =
                    getCleanerIdForUser(user.getUserId());

            for (Complaint complaint : complaints) {

                if (complaint.getCleanerId()
                        .equals(cleanerId)) {

                    return complaints;
                }
            }

            throw new ResourceNotFoundException(
                    "You can access complaints only for your assigned bookings");
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access complaints");
    }

    // ============================================================
    // SECURE GET BY CUSTOMER
    // ============================================================

    public List<Complaint> getComplaintsByCustomerIdForLoggedInUser(
            Long customerId,
            String email) {

        User user = getUserByEmail(email);

        // ADMIN
        if ("ADMIN".equals(user.getRole())) {

            if (!userRepository.existsById(customerId)) {

                throw new ResourceNotFoundException(
                        "Customer does not exist");
            }

            return complaintRepository.findByCustomerId(
                    customerId);
        }

        // CUSTOMER
        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(customerId)) {

                throw new ResourceNotFoundException(
                        "You can access only your own customer complaints");
            }

            return complaintRepository.findByCustomerId(
                    customerId);
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access customer complaints");
    }

    // ============================================================
    // SECURE GET BY CLEANER
    // ============================================================

    public List<Complaint> getComplaintsByCleanerIdForLoggedInUser(
            Long cleanerId,
            String email) {

        User user = getUserByEmail(email);

        // ADMIN
        if ("ADMIN".equals(user.getRole())) {

            return complaintRepository.findByCleanerId(
                    cleanerId);
        }

        // CLEANER
        if ("CLEANER".equals(user.getRole())) {

            Long loggedInCleanerId =
                    getCleanerIdForUser(user.getUserId());

            if (!loggedInCleanerId.equals(cleanerId)) {

                throw new ResourceNotFoundException(
                        "You can access only your own cleaner complaints");
            }

            return complaintRepository.findByCleanerId(
                    cleanerId);
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access cleaner complaints");
    }

    // ============================================================
    // SECURE CREATE COMPLAINT
    // ============================================================

    public Complaint createComplaintForLoggedInUser(
            ComplaintRequest request,
            String email) {

        User user = getUserByEmail(email);

        // Only CUSTOMER can create complaints
        if (!"CUSTOMER".equals(user.getRole())) {

            throw new ResourceNotFoundException(
                    "Only customers can create complaints");
        }

        // Customer ID must match logged-in user
        if (!user.getUserId()
                .equals(request.getCustomerId())) {

            throw new ResourceNotFoundException(
                    "You can create a complaint only for yourself");
        }

        return createComplaint(request);
    }

    // ============================================================
    // SECURE UPDATE COMPLAINT STATUS
    // ============================================================

    public Complaint updateComplaintStatusForLoggedInUser(
            Long complaintId,
            ComplaintStatusRequest request,
            String email) {

        User user = getUserByEmail(email);

        Complaint complaint = complaintRepository.findById(
                complaintId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Complaint does not exist"));

        // ADMIN can update any complaint
        if ("ADMIN".equals(user.getRole())) {

            complaint.setComplaintStatus(
                    request.getComplaintStatus());

            complaint.setResolutionNotes(
                    request.getResolutionNotes());

            complaint.setResolvedBy(user.getUserId());

            return complaintRepository.save(complaint);
        }

        // CLEANER can update only complaints assigned to them
        if ("CLEANER".equals(user.getRole())) {

            Long cleanerId =
                    getCleanerIdForUser(user.getUserId());

            if (!complaint.getCleanerId()
                    .equals(cleanerId)) {

                throw new ResourceNotFoundException(
                        "You can update only complaints assigned to you");
            }

            complaint.setComplaintStatus(
                    request.getComplaintStatus());

            complaint.setResolutionNotes(
                    request.getResolutionNotes());

            complaint.setResolvedBy(user.getUserId());

            return complaintRepository.save(complaint);
        }

        // CUSTOMER cannot change complaint status
        throw new ResourceNotFoundException(
                "Customers cannot update complaint status");
    }

    // ============================================================
    // HELPER — GET USER
    // ============================================================

    private User getUserByEmail(String email) {

        return userRepository.findByEmail(email)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Logged-in user does not exist"));
    }

    // ============================================================
    // HELPER — GET CLEANER PROFILE ID
    // ============================================================

    private Long getCleanerIdForUser(Long userId) {

        CleanerProfile cleanerProfile =
                cleanerProfileRepository.findByUserId(userId)
                        .orElseThrow(() ->
                                new ResourceNotFoundException(
                                        "Cleaner profile does not exist"));

        return cleanerProfile.getCleanerId();
    }
}