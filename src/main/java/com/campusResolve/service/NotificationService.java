package com.campusResolve.service;

import com.campusResolve.common.AppException;
import com.campusResolve.dto.NotificationResponse;
import com.campusResolve.repository.InAppNotificationRepository;
import com.campusResolve.security.AuthUser;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.time.Instant;

@Service
public class NotificationService {

    private final InAppNotificationRepository notificationRepository;

    public NotificationService(InAppNotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<NotificationResponse> list(AuthUser auth) {
        return notificationRepository.findByUserIdOrderByCreatedAtDesc(auth.id())
                .stream().map(NotificationResponse::from).toList();
    }

    @Transactional
    public NotificationResponse markRead(Long notificationId, AuthUser auth) {
        var notification = notificationRepository.findByIdAndUserId(notificationId, auth.id())
                .orElseThrow(() -> AppException.notFound("NOTIFICATION_NOT_FOUND", "Notification was not found"));
        notification.markRead();
        return NotificationResponse.from(notification);
    }

    @Transactional(readOnly = true)
    public long unreadCount(AuthUser auth) {
        return notificationRepository.countByUserIdAndReadAtIsNull(auth.id());
    }

    @Transactional
    public int markAllRead(AuthUser auth) {
        return notificationRepository.markAllRead(auth.id(), Instant.now());
    }
}
