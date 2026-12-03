package com.tasksync.service;

import com.tasksync.entity.Notification;
import com.tasksync.repository.NotificationRepository;
import com.tasksync.websocket.RealtimeEvent;
import com.tasksync.websocket.TaskSyncEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class NotificationService {
    private final NotificationRepository notifications;
    private final ApplicationEventPublisher events;

    @Transactional
    public Notification create(Long userId, String type, String message, Long resourceId, Long projectId, String dedupeKey) {
        if (dedupeKey != null) {
            var existing = notifications.findByDedupeKey(dedupeKey);
            if (existing.isPresent()) return existing.get();
        }
        Notification notification = new Notification();
        notification.setUserId(userId);
        notification.setType(type);
        notification.setMessage(message);
        notification.setResourceId(resourceId);
        notification.setDedupeKey(dedupeKey);
        notification = notifications.saveAndFlush(notification);
        events.publishEvent(RealtimeEvent.user(userId,
                new TaskSyncEvent("NOTIFICATION_CREATED", projectId, notification.getId(),
                        Map.of("notificationId", notification.getId(), "type", type,
                                "message", message, "resourceId", resourceId == null ? 0L : resourceId))));
        return notification;
    }
}
