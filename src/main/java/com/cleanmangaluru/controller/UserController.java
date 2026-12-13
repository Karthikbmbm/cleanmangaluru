package com.cleanmangaluru.controller;

import com.cleanmangaluru.dto.RegisterRequest;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.service.UserService;

import jakarta.validation.Valid;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {

        this.userService = userService;
    }

    @GetMapping
    public List<User> getAllUsers() {

        return userService.getAllUsers();
    }

    @GetMapping("/{userId}")
    public Optional<User> getUserById(
            @PathVariable Long userId) {

        return userService.getUserById(userId);
    }

    @GetMapping("/role/{role}")
    public List<User> getUsersByRole(
            @PathVariable String role) {

        return userService.getUsersByRole(role);
    }

    @GetMapping("/me")
    public User getLoggedInUser(
            Authentication authentication) {

        return userService.getUserByEmail(
                authentication.getName()
        );
    }

    @PostMapping("/register")
    public User registerUser(
            @Valid @RequestBody RegisterRequest request) {

        return userService.registerUser(request);
    }
}