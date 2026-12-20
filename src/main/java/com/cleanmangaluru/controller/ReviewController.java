package com.cleanmangaluru.controller;

import com.cleanmangaluru.dto.ReviewRequest;
import com.cleanmangaluru.dto.ReviewUpdateRequest;
import com.cleanmangaluru.entity.Review;
import com.cleanmangaluru.service.ReviewService;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    // ============================================================
    // PUBLIC REVIEWS FOR HOME PAGE
    // ============================================================

    @GetMapping("/public")
    public ResponseEntity<List<Review>> getPublicReviews() {

        return ResponseEntity.ok(
                reviewService.getAllReviews()
        );
    }

    // ============================================================
    // GET REVIEWS FOR LOGGED-IN USER
    // ============================================================

    @GetMapping
    public List<Review> getAllReviews(
            Authentication authentication) {

        return reviewService.getReviewsForLoggedInUser(
                authentication.getName());
    }

    // ============================================================
    // GET REVIEW BY ID
    // ============================================================

    @GetMapping("/{reviewId}")
    public Review getReviewById(
            @PathVariable Long reviewId,
            Authentication authentication) {

        return reviewService.getReviewByIdForLoggedInUser(
                reviewId,
                authentication.getName());
    }

    // ============================================================
    // GET REVIEW BY BOOKING
    // ============================================================

    @GetMapping("/booking/{bookingId}")
    public Review getReviewByBookingId(
            @PathVariable Long bookingId,
            Authentication authentication) {

        Review review = reviewService.getReviewByBookingId(
                bookingId).orElse(null);

        if (review == null) {
            return null;
        }

        return reviewService.getReviewByIdForLoggedInUser(
                review.getReviewId(),
                authentication.getName());
    }

    // ============================================================
    // GET REVIEWS BY CUSTOMER
    // ============================================================

    @GetMapping("/customer/{customerId}")
    public List<Review> getReviewsByCustomerId(
            @PathVariable Long customerId,
            Authentication authentication) {

        return reviewService.getReviewsByCustomerIdForLoggedInUser(
                customerId,
                authentication.getName());
    }

    // ============================================================
    // GET REVIEWS BY CLEANER
    // ============================================================

    @GetMapping("/cleaner/{cleanerId}")
    public List<Review> getReviewsByCleanerId(
            @PathVariable Long cleanerId,
            Authentication authentication) {

        return reviewService.getReviewsByCleanerIdForLoggedInUser(
                cleanerId,
                authentication.getName());
    }

    // ============================================================
    // CREATE REVIEW
    // ============================================================

    @PostMapping
    public Review createReview(
            @Valid @RequestBody ReviewRequest request,
            Authentication authentication) {

        return reviewService.createReviewForLoggedInUser(
                request,
                authentication.getName());
    }

    // ============================================================
    // UPDATE REVIEW
    // ============================================================

    @PutMapping("/{reviewId}")
    public Review updateReview(
            @PathVariable Long reviewId,
            @Valid @RequestBody ReviewUpdateRequest request,
            Authentication authentication) {

        return reviewService.updateReviewForLoggedInUser(
                reviewId,
                request,
                authentication.getName());
    }

    // ============================================================
    // DELETE REVIEW
    // ============================================================

    @DeleteMapping("/{reviewId}")
    public String deleteReview(
            @PathVariable Long reviewId,
            Authentication authentication) {

        reviewService.deleteReviewForLoggedInUser(
                reviewId,
                authentication.getName());

        return "Review deleted successfully";
    }
}