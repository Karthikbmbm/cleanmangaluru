package com.cleanmangaluru.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.cleanmangaluru.entity.Notification;
import com.cleanmangaluru.entity.User;
import com.cleanmangaluru.exception.ForbiddenOperationException;
import com.cleanmangaluru.repository.NotificationRepository;
import com.cleanmangaluru.repository.UserRepository;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    private static final Long USER_ID = 1L;
    private static final Long OTHER_USER_ID = 2L;
    private static final Long NOTIFICATION_ID = 10L;
    private static final String EMAIL = "customer@example.com";

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private NotificationService notificationService;

    private User user;

    @BeforeEach
void setUp() {
    user = mock(User.class);
}

    @Test
    void shouldCreateNotificationSuccessfully() {

        when(userRepository.existsById(USER_ID)).thenReturn(true);

        when(notificationRepository.save(any(Notification.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Notification result = notificationService.createNotification(
                USER_ID,
                " Booking Created ",
                " Your booking was created successfully. ",
                " BOOKING_CREATED ",
                100L);

        assertEquals(USER_ID, result.getUserId());
        assertEquals("Booking Created", result.getTitle());
        assertEquals(
                "Your booking was created successfully.",
                result.getMessage());
        assertEquals("BOOKING_CREATED", result.getNotificationType());
        assertEquals(100L, result.getRelatedBookingId());
        assertFalse(result.getRead());

        verify(notificationRepository).save(any(Notification.class));
    }

    @Test
    void shouldRejectInvalidUserIdDuringCreation() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.createNotification(
                        0L, "Title", "Message", "TYPE", 100L));

        assertEquals(400, exception.getStatusCode().value());
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void shouldRejectNotificationForMissingUser() {

        when(userRepository.existsById(USER_ID)).thenReturn(false);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.createNotification(
                        USER_ID, "Title", "Message", "TYPE", 100L));

        assertEquals(404, exception.getStatusCode().value());

        verify(notificationRepository, never())
                .save(any(Notification.class));
    }

    @Test
    void shouldRejectBlankNotificationTitle() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.createNotification(
                        USER_ID, " ", "Message", "TYPE", 100L));

        assertEquals(400, exception.getStatusCode().value());
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void shouldRejectInvalidRelatedBookingId() {

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.createNotification(
                        USER_ID, "Title", "Message", "TYPE", 0L));

        assertEquals(400, exception.getStatusCode().value());
        verifyNoInteractions(notificationRepository);
    }

    @Test
    void shouldGetMyNotifications() {

        stubAuthenticatedUser();

        Notification notification = createNotification(USER_ID);

        when(notificationRepository
                .findByUserIdOrderByCreatedAtDescNotificationIdDesc(USER_ID))
                .thenReturn(List.of(notification));

        List<Notification> result =
                notificationService.getMyNotifications(EMAIL);

        assertEquals(1, result.size());
        assertEquals(USER_ID, result.get(0).getUserId());

        verify(notificationRepository)
                .findByUserIdOrderByCreatedAtDescNotificationIdDesc(USER_ID);
    }

    @Test
    void shouldGetMyUnreadNotifications() {

        stubAuthenticatedUser();

        Notification notification = createNotification(USER_ID);

        when(notificationRepository
                .findByUserIdAndReadFalseOrderByCreatedAtDescNotificationIdDesc(
                        USER_ID))
                .thenReturn(List.of(notification));

        List<Notification> result =
                notificationService.getMyUnreadNotifications(EMAIL);

        assertEquals(1, result.size());
        assertFalse(result.get(0).getRead());

        verify(notificationRepository)
                .findByUserIdAndReadFalseOrderByCreatedAtDescNotificationIdDesc(
                        USER_ID);
    }

    @Test
    void shouldMarkOwnNotificationAsRead() {

        stubAuthenticatedUser();

        Notification notification = createNotification(USER_ID);

        when(notificationRepository.findById(NOTIFICATION_ID))
                .thenReturn(Optional.of(notification));

        when(notificationRepository.save(notification))
                .thenReturn(notification);

        Notification result = notificationService.markAsRead(
                NOTIFICATION_ID, EMAIL);

        assertTrue(result.getRead());
        verify(notificationRepository).save(notification);
    }

    @Test
    void shouldNotSaveNotificationAgainWhenAlreadyRead() {

        stubAuthenticatedUser();

        Notification notification = createNotification(USER_ID);
        notification.setRead(true);

        when(notificationRepository.findById(NOTIFICATION_ID))
                .thenReturn(Optional.of(notification));

        Notification result = notificationService.markAsRead(
                NOTIFICATION_ID, EMAIL);

        assertTrue(result.getRead());

        verify(notificationRepository, never())
                .save(any(Notification.class));
    }

    @Test
    void shouldRejectAnotherUsersNotification() {

        stubAuthenticatedUser();

        Notification notification = createNotification(OTHER_USER_ID);

        when(notificationRepository.findById(NOTIFICATION_ID))
                .thenReturn(Optional.of(notification));

        assertThrows(
                ForbiddenOperationException.class,
                () -> notificationService.markAsRead(
                        NOTIFICATION_ID, EMAIL));

        verify(notificationRepository, never())
                .save(any(Notification.class));
    }

    @Test
    void shouldReturnNotFoundWhenNotificationDoesNotExist() {

        stubAuthenticatedUser();

        when(notificationRepository.findById(NOTIFICATION_ID))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.markAsRead(
                        NOTIFICATION_ID, EMAIL));

        assertEquals(404, exception.getStatusCode().value());

        verify(notificationRepository, never())
                .save(any(Notification.class));
    }

    @Test
    void shouldReturnNotFoundWhenUserDoesNotExist() {

        when(userRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> notificationService.getMyNotifications(EMAIL));

        assertEquals(404, exception.getStatusCode().value());

        verifyNoInteractions(notificationRepository);
    }

   private void stubAuthenticatedUser() {

    when(user.getUserId()).thenReturn(USER_ID);

    when(userRepository.findByEmail(EMAIL))
            .thenReturn(Optional.of(user));
}

    private Notification createNotification(Long userId) {

        Notification notification = new Notification();

        notification.setNotificationId(NOTIFICATION_ID);
        notification.setUserId(userId);
        notification.setTitle("Booking Created");
        notification.setMessage("Your booking was created.");
        notification.setNotificationType("BOOKING_CREATED");
        notification.setRelatedBookingId(100L);
        notification.setRead(false);

        return notification;
    }
}