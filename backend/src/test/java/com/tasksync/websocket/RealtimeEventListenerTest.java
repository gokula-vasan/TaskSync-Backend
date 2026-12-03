package com.tasksync.websocket;

import org.junit.jupiter.api.Test;
import org.springframework.messaging.simp.SimpMessagingTemplate;

import java.util.Map;

import static org.mockito.Mockito.*;

class RealtimeEventListenerTest {
    @Test
    void projectEventIsSentToProjectTopic() {
        SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
        RealtimeEventListener listener = new RealtimeEventListener(messaging);
        TaskSyncEvent event = new TaskSyncEvent("TASK_DELETED", 9L, 42L, Map.of("taskId", 42L));

        listener.afterCommit(RealtimeEvent.project(event));

        verify(messaging).convertAndSend("/topic/projects/9", event);
        verifyNoMoreInteractions(messaging);
    }

    @Test
    void notificationEventIsSentToOnlyTheUsersQueue() {
        SimpMessagingTemplate messaging = mock(SimpMessagingTemplate.class);
        RealtimeEventListener listener = new RealtimeEventListener(messaging);
        TaskSyncEvent event = new TaskSyncEvent("NOTIFICATION_CREATED", null, 7L,
                Map.of("notificationId", 7L));

        listener.afterCommit(RealtimeEvent.user(3L, event));

        verify(messaging).convertAndSendToUser("3", "/queue/notifications", event);
        verifyNoMoreInteractions(messaging);
    }
}
