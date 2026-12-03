package com.tasksync.websocket;

import lombok.RequiredArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
@RequiredArgsConstructor
public class RealtimeEventListener {
    private final SimpMessagingTemplate messaging;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void afterCommit(RealtimeEvent event) {
        if (event.recipientUserId() != null) {
            messaging.convertAndSendToUser(event.recipientUserId().toString(), "/queue/notifications", event.payload());
        } else if (event.payload().projectId() != null) {
            messaging.convertAndSend("/topic/projects/" + event.payload().projectId(), event.payload());
        }
    }
}
