package com.cleanmangaluru.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.cleanmangaluru.entity.Notification;

public interface NotificationRepository
        extends JpaRepository<Notification, Long> {

    List<Notification> findByUserIdOrderByCreatedAtDescNotificationIdDesc(
            Long userId);

    List<Notification> findByUserIdAndReadFalseOrderByCreatedAtDescNotificationIdDesc(
            Long userId);
}