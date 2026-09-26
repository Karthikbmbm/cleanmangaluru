package com.cleanmangaluru.admin;

import com.cleanmangaluru.entity.Booking;
import com.cleanmangaluru.entity.Complaint;
import com.cleanmangaluru.entity.Payment;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.service.BookingService;
import com.cleanmangaluru.service.ComplaintService;
import com.cleanmangaluru.service.PaymentService;
import com.cleanmangaluru.service.UserService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserService userService;
    private final BookingService bookingService;
    private final PaymentService paymentService;
    private final ComplaintService complaintService;

    public AdminController(
            UserService userService,
            BookingService bookingService,
            PaymentService paymentService,
            ComplaintService complaintService) {

        this.userService = userService;
        this.bookingService = bookingService;
        this.paymentService = paymentService;
        this.complaintService = complaintService;
    }

    @GetMapping("/users")
    public List<User> getAllUsers() {
        return userService.getAllUsers();
    }

    @GetMapping("/bookings")
    public List<Booking> getAllBookings() {
        return bookingService.getAllBookings();
    }

    @GetMapping("/payments")
    public List<Payment> getAllPayments() {
        return paymentService.getAllPayments();
    }

    @GetMapping("/complaints")
    public List<Complaint> getAllComplaints() {
        return complaintService.getAllComplaints();
    }
}