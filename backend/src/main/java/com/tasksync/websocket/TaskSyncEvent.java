package com.tasksync.websocket;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

public record TaskSyncEvent(String eventId, String eventType, Long projectId, Long resourceId,
                            Map<String, Object> data, Instant timestamp) {
    public TaskSyncEvent(String eventType, Long projectId, Long resourceId, Map<String, Object> data) {
        this(UUID.randomUUID().toString(), eventType, projectId, resourceId, Map.copyOf(data), Instant.now());
    }
}
