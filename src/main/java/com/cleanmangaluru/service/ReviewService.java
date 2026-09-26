package com.cleanmangaluru.service;

import com.cleanmangaluru.dto.ReviewRequest;
import com.cleanmangaluru.dto.ReviewUpdateRequest;
import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.CleanerProfile;
import com.cleanmangaluru.entity.Review;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.exception.ResourceNotFoundException;
import com.cleanmangaluru.repository.BookingRepository;
import com.cleanmangaluru.repository.CleanerProfileRepository;
import com.cleanmangaluru.repository.ReviewRepository;
import com.cleanmangaluru.repository.UserRepository;

import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final CleanerProfileRepository cleanerProfileRepository;

    public ReviewService(
            ReviewRepository reviewRepository,
            BookingRepository bookingRepository,
            UserRepository userRepository,
            CleanerProfileRepository cleanerProfileRepository) {

        this.reviewRepository = reviewRepository;
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.cleanerProfileRepository = cleanerProfileRepository;
    }

    // ============================================================
    // EXISTING METHODS
    // ============================================================

    public List<Review> getAllReviews() {
        return reviewRepository.findAll();
    }

    public Optional<Review> getReviewById(Long reviewId) {
        return reviewRepository.findById(reviewId);
    }

    public Optional<Review> getReviewByBookingId(Long bookingId) {
        return reviewRepository.findByBookingId(bookingId);
    }

    public List<Review> getReviewsByCustomerId(Long customerId) {
        return reviewRepository.findByCustomerId(customerId);
    }

    public List<Review> getReviewsByCleanerId(Long cleanerId) {
        return reviewRepository.findByCleanerId(cleanerId);
    }

    // ============================================================
    // CREATE REVIEW
    // ============================================================

    public Review createReview(ReviewRequest request) {

        Booking booking = bookingRepository.findById(request.getBookingId())
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Booking does not exist"));

        if (!booking.getCustomerId().equals(request.getCustomerId())) {
            throw new ResourceNotFoundException(
                    "Booking does not belong to the selected customer");
        }

        if (!"COMPLETED".equals(booking.getBookingStatus())) {
            throw new ResourceNotFoundException(
                    "Review can be submitted only for completed bookings");
        }

        if (booking.getCleanerId() == null) {
            throw new ResourceNotFoundException(
                    "No cleaner is assigned to this booking");
        }

        if (!booking.getCleanerId().equals(request.getCleanerId())) {
            throw new ResourceNotFoundException(
                    "Selected cleaner does not belong to this booking");
        }

        if (reviewRepository.findByBookingId(request.getBookingId())
                .isPresent()) {

            throw new ResourceNotFoundException(
                    "A review already exists for this booking");
        }

        Review review = new Review();

        review.setBookingId(request.getBookingId());
        review.setCustomerId(request.getCustomerId());
        review.setCleanerId(request.getCleanerId());
        review.setRating(request.getRating());
        review.setReviewText(request.getReviewText());

        return reviewRepository.save(review);
    }

    // ============================================================
    // UPDATE REVIEW
    // ============================================================

    public Review updateReview(
            Long reviewId,
            ReviewUpdateRequest request) {

        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Review does not exist"));

        review.setRating(request.getRating());
        review.setReviewText(request.getReviewText());

        return reviewRepository.save(review);
    }

    // ============================================================
    // DELETE REVIEW
    // ============================================================

    public void deleteReview(Long reviewId) {

        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Review does not exist"));

        reviewRepository.delete(review);
    }

    // ============================================================
    // SECURE GET REVIEWS
    // ============================================================

    public List<Review> getReviewsForLoggedInUser(String email) {

        User user = getUserByEmail(email);

        // ADMIN can see all reviews
        if ("ADMIN".equals(user.getRole())) {
            return reviewRepository.findAll();
        }

        // CUSTOMER can see their own reviews
        if ("CUSTOMER".equals(user.getRole())) {
            return reviewRepository.findByCustomerId(user.getUserId());
        }

        // CLEANER can see reviews written about them
        if ("CLEANER".equals(user.getRole())) {

            Long cleanerId = getCleanerIdForUser(user.getUserId());

            return reviewRepository.findByCleanerId(cleanerId);
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access reviews");
    }

    // ============================================================
    // SECURE GET REVIEW BY ID
    // ============================================================

    public Review getReviewByIdForLoggedInUser(
            Long reviewId,
            String email) {

        User user = getUserByEmail(email);

        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Review does not exist"));

        // ADMIN
        if ("ADMIN".equals(user.getRole())) {
            return review;
        }

        // CUSTOMER
        if ("CUSTOMER".equals(user.getRole())
                && review.getCustomerId().equals(user.getUserId())) {

            return review;
        }

        // CLEANER
        if ("CLEANER".equals(user.getRole())) {

            Long cleanerId = getCleanerIdForUser(user.getUserId());

            if (review.getCleanerId().equals(cleanerId)) {
                return review;
            }
        }

        throw new ResourceNotFoundException(
                "You can access only your own reviews");
    }

    // ============================================================
    // SECURE GET BY CUSTOMER
    // ============================================================

    public List<Review> getReviewsByCustomerIdForLoggedInUser(
            Long customerId,
            String email) {

        User user = getUserByEmail(email);

        // ADMIN can see any customer's reviews
        if ("ADMIN".equals(user.getRole())) {
            return reviewRepository.findByCustomerId(customerId);
        }

        // CUSTOMER can see only their own reviews
        if ("CUSTOMER".equals(user.getRole())) {

            if (!user.getUserId().equals(customerId)) {
                throw new ResourceNotFoundException(
                        "You can access only your own customer reviews");
            }

            return reviewRepository.findByCustomerId(customerId);
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access customer reviews");
    }

    // ============================================================
    // SECURE GET BY CLEANER
    // ============================================================

    public List<Review> getReviewsByCleanerIdForLoggedInUser(
            Long cleanerId,
            String email) {

        User user = getUserByEmail(email);

        // ADMIN can see any cleaner's reviews
        if ("ADMIN".equals(user.getRole())) {
            return reviewRepository.findByCleanerId(cleanerId);
        }

        // CLEANER can see only their own reviews
        if ("CLEANER".equals(user.getRole())) {

            Long loggedInCleanerId =
                    getCleanerIdForUser(user.getUserId());

            if (!loggedInCleanerId.equals(cleanerId)) {
                throw new ResourceNotFoundException(
                        "You can access only your own cleaner reviews");
            }

            return reviewRepository.findByCleanerId(cleanerId);
        }

        throw new ResourceNotFoundException(
                "You are not allowed to access cleaner reviews");
    }

    // ============================================================
    // SECURE CREATE REVIEW
    // ============================================================

    public Review createReviewForLoggedInUser(
            ReviewRequest request,
            String email) {

        User user = getUserByEmail(email);

        // Only CUSTOMER can create reviews
        if (!"CUSTOMER".equals(user.getRole())) {
            throw new ResourceNotFoundException(
                    "Only customers can create reviews");
        }

        // Customer ID must match logged-in user
        if (!user.getUserId().equals(request.getCustomerId())) {
            throw new ResourceNotFoundException(
                    "You can create a review only for yourself");
        }

        return createReview(request);
    }

    // ============================================================
    // SECURE UPDATE REVIEW
    // ============================================================

    public Review updateReviewForLoggedInUser(
            Long reviewId,
            ReviewUpdateRequest request,
            String email) {

        User user = getUserByEmail(email);

        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Review does not exist"));

        // ADMIN
        if ("ADMIN".equals(user.getRole())) {

            review.setRating(request.getRating());
            review.setReviewText(request.getReviewText());

            return reviewRepository.save(review);
        }

        // CUSTOMER owns review
        if (!"CUSTOMER".equals(user.getRole())
                || !review.getCustomerId().equals(user.getUserId())) {

            throw new ResourceNotFoundException(
                    "You can update only your own review");
        }

        review.setRating(request.getRating());
        review.setReviewText(request.getReviewText());

        return reviewRepository.save(review);
    }

    // ============================================================
    // SECURE DELETE REVIEW
    // ============================================================

    public void deleteReviewForLoggedInUser(
            Long reviewId,
            String email) {

        User user = getUserByEmail(email);

        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() ->
                        new ResourceNotFoundException(
                                "Review does not exist"));

        // ADMIN
        if ("ADMIN".equals(user.getRole())) {

            reviewRepository.delete(review);
            return;
        }

        // CUSTOMER owns review
        if (!"CUSTOMER".equals(user.getRole())
                || !review.getCustomerId().equals(user.getUserId())) {

            throw new ResourceNotFoundException(
                    "You can delete only your own review");
        }

        reviewRepository.delete(review);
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