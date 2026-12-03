package com.tasksync.websocket;

public record RealtimeEvent(Long recipientUserId, TaskSyncEvent payload) {
    public static RealtimeEvent project(TaskSyncEvent event) { return new RealtimeEvent(null, event); }
    public static RealtimeEvent user(Long userId, TaskSyncEvent event) { return new RealtimeEvent(userId, event); }
}
