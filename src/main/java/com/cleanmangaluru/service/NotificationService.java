package com.cleanmangaluru.service;

import java.util.List;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.cleanmangaluru.entity.Notification;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.exception.ForbiddenOperationException;
import com.cleanmangaluru.repository.NotificationRepository;
import com.cleanmangaluru.repository.UserRepository;

@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;

    public NotificationService(
            NotificationRepository notificationRepository,
            UserRepository userRepository) {

        this.notificationRepository = notificationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Notification createNotification(
            Long userId,
            String title,
            String message,
            String notificationType,
            Long relatedBookingId) {

        validatePositiveId(userId, "User ID");

        title = validateText(title, "Title", 150);
        message = validateText(message, "Message", 500);
        notificationType = validateText(
                notificationType, "Notification type", 50);

        if (relatedBookingId != null && relatedBookingId <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Related booking ID must be positive");
        }

        if (!userRepository.existsById(userId)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Notification recipient does not exist");
        }

        Notification notification = new Notification();

        notification.setUserId(userId);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setNotificationType(notificationType);
        notification.setRelatedBookingId(relatedBookingId);
        notification.setRead(false);

        return notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public List<Notification> getMyNotifications(String email) {

        Long userId = getUserIdByEmail(email);

        return notificationRepository
                .findByUserIdOrderByCreatedAtDescNotificationIdDesc(userId);
    }

    @Transactional(readOnly = true)
    public List<Notification> getMyUnreadNotifications(String email) {

        Long userId = getUserIdByEmail(email);

        return notificationRepository
                .findByUserIdAndReadFalseOrderByCreatedAtDescNotificationIdDesc(
                        userId);
    }

    @Transactional
    public Notification markAsRead(Long notificationId, String email) {

        validatePositiveId(notificationId, "Notification ID");

        Long userId = getUserIdByEmail(email);

        Notification notification = notificationRepository
                .findById(notificationId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Notification does not exist"));

        if (!Objects.equals(notification.getUserId(), userId)) {
            throw new ForbiddenOperationException(
                    "You are not authorized to access this notification");
        }

        if (!notification.getRead()) {
            notification.setRead(true);
            return notificationRepository.save(notification);
        }

        return notification;
    }

    private Long getUserIdByEmail(String email) {

        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Authenticated user is required");
        }

        User user = userRepository.findByEmail(email.trim())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User account does not exist"));

        return user.getUserId();
    }

    private void validatePositiveId(Long id, String fieldName) {

        if (id == null || id <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " must be positive");
        }
    }

    private String validateText(
            String value,
            String fieldName,
            int maximumLength) {

        if (value == null || value.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " is required");
        }

        String normalizedValue = value.trim();

        if (normalizedValue.length() > maximumLength) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    fieldName + " cannot exceed "
                            + maximumLength + " characters");
        }

        return normalizedValue;
    }
}