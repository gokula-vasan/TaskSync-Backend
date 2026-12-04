# TaskSync WebSocket contract

Endpoint: `ws://localhost:8080/ws` using native WebSocket with STOMP (no SockJS). The handshake uses the same required `FRONTEND_ORIGIN` setting as REST CORS. STOMP application prefix is `/app`; simple broker prefixes are `/topic` and `/queue`; user destination prefix is `/user`.

The HTTP WebSocket upgrade at `/ws` is permitted by the REST security filter so the client can establish the transport. Authentication is then required in the STOMP `CONNECT` frame as described below; an unauthenticated STOMP session is rejected.

## Connect and authorization

Send the JWT as a STOMP CONNECT native header:

```text
CONNECT
accept-version:1.2
Authorization:Bearer <accessToken>
heart-beat:10000,10000

\0
```

CONNECT validates the same signed, unexpired JWT as REST and assigns the user ID as the STOMP principal. Allowed subscriptions are `/topic/projects/{projectId}` for a current team member of that project's team, or `/user/queue/notifications` for the authenticated user. Other destinations are rejected. Client SEND frames are rejected; use REST APIs for changes. CORS does not replace authentication or membership checks.

## Event envelope

Events are delivered only by the `@TransactionalEventListener(AFTER_COMMIT)`, so a rolled-back database transaction cannot emit a message. Project events go to `/topic/projects/{projectId}`. Notification events go to the target user's `/user/queue/notifications` destination.

```json
{
  "eventId": "uuid",
  "eventType": "TASK_STATUS_CHANGED",
  "projectId": 3,
  "resourceId": 12,
  "data": {},
  "timestamp": "2026-12-03T09:00:00Z"
}
```

`timestamp` is UTC. `projectId` and `resourceId` are resource identifiers; deletion messages still include the deleted resource ID.

## Event types and `data`

| Event type | Project destination data |
|---|---|
| `TASK_CREATED` | `{taskId,title,status,priority,version}` |
| `TASK_UPDATED` | `{taskId,title,status,priority,version}` |
| `TASK_DELETED` | `{taskId}` |
| `TASK_STATUS_CHANGED` | `{taskId,oldStatus,status,version}` |
| `TASK_ASSIGNED` | `{taskId,assigneeIds,version}` (IDs after the assignment update) |
| `COMMENT_CREATED` | `{commentId,taskId,authorId,body}` |
| `COMMENT_UPDATED` | `{commentId,taskId,body}` |
| `COMMENT_DELETED` | `{commentId,taskId}` |
| `NOTIFICATION_CREATED` | `{notificationId,type,message,resourceId}`; sent to the user's queue |

Task and comment modifications use REST. Notifications are created transactionally for assignment, status change, new comment, and due-today reminder workflows; each generated notification also queues `NOTIFICATION_CREATED` after commit. Updating or deleting a comment does not create a notification.

## Reconnect and sync

On transport loss, reconnect the WebSocket and send a fresh CONNECT with the current access token. Subscribe again after CONNECTED, then refetch task/project/comment/notification state from REST; events are live updates, not a durable event log. `GET /api/tasks/{id}`, project task lists, comments, dashboard, and notifications are the synchronization sources. Event delivery is not retained while a client is offline.
