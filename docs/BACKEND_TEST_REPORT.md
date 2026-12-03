# TaskSync backend final verification report

**Verification date:** 2026-12-03
**Live target:** `http://localhost:8080`
**Database:** MySQL-backed runtime as reported by the project owner. Existing dedicated QA records were read after the owner's restart and remained present. No existing user records were deleted.

## Overall result

- **Live REST:** authentication, users, teams, roles, projects, tasks, assignment changes, comments, notifications, activity, analytics, validation, CORS, Swagger, and OpenAPI were exercised successfully. The unchanged/add/remove assignee regression passed against the restarted application.
- **Automated suite:** `mvn "-Dmaven.repo.local=D:/TaskSync/.m2/repository" clean test` — **BUILD SUCCESS**, 12 tests, 0 failures, 0 errors, 0 skipped. It compiled all 45 production sources. Flyway V1–V3 ran on isolated H2 before Hibernate `ddl-auto: validate`.
- **Live WebSocket:** against the restarted application, JWT-authenticated STOMP connections and authorized project subscriptions passed. The outsider subscription was rejected. Task create/update/status and comment events reached authorized project subscribers; comment/status personal notifications reached the owner queue.
- **Deadline reminder:** the live scheduled job created durable `DEADLINE` notifications for both assignees. They were observed at 08:27:23 UTC, after the bounded WebSocket probe ended, so a deadline-specific live queue frame was not observed. Automated integration coverage also verifies persistence and deduplication.

## Live REST results

| Test | Endpoint | Expected | Actual | Result |
|---|---|---|---|---|
| Register dedicated QA accounts and issue JWTs | `POST /api/auth/register`, `POST /api/auth/login` | 201 registration; 200 login with bearer token | 201/200 for all QA accounts | **PASS** |
| Verify authenticated profile and reject missing JWT | `GET /api/auth/me` | 200 with JWT; 401 without JWT | 200 / 401 | **PASS** |
| Search users | `GET /api/users/search?q=...` | 200; registered QA member returned | 200; expected member found | **PASS** |
| Validate registration input | `POST /api/auth/register` with invalid fields | 400 validation response | 400 `VALIDATION_ERROR` | **PASS** |
| Create team and add/list members | `POST /api/teams`, `POST /api/teams/{id}/members`, `GET /api/teams/{id}/members` | 201/201/200 | 201/201/200; expected members listed | **PASS** |
| Role authorization | Member creates project; owner promotes/demotes leader | Member gets 403; role changes get 200 | 403; role changes 200 | **PASS** |
| Project lifecycle and access | `POST/GET/PUT /api/projects`, `GET /api/teams/{id}/projects` | Create 201; reads/authorized update 200 | 201/200/200/200 | **PASS** |
| Task create, read, filters, and member list | `POST /api/tasks`, `GET /api/tasks/{id}`, `GET /api/projects/{id}/tasks`, `GET /api/tasks/my-tasks` | 201/200/200/200 | All expected responses; assigned task visible | **PASS** |
| Unchanged assignee set | `PATCH /api/tasks/{id}/assignees` with current assignees/version | 200; no duplicate-key conflict | 200; current assignee set retained | **PASS** |
| Add assignee | `PATCH /api/tasks/{id}/assignees` with an additional member | 200; both members assigned | 200; both returned | **PASS** |
| Remove assignee | `PATCH /api/tasks/{id}/assignees` with one member removed | 200; removed member no longer sees task | 200; remaining set correct; removed member's task list excludes it | **PASS** |
| Task update and status/version checks | `PUT /api/tasks/{id}`, `PATCH /api/tasks/{id}/status` | 200 for current version; 409 for stale version | 200 and 409 | **PASS** |
| Task validation | `POST /api/tasks` with blank title; invalid status enum | 400 validation/request error | 400 `VALIDATION_ERROR` / `INVALID_REQUEST` | **PASS** |
| Comment create/list/update/delete | `POST/GET /api/tasks/{id}/comments`, `PUT/DELETE /api/comments/{id}` | 201/200/200/204 | 201/200/200/204 | **PASS** |
| Activity log | `GET /api/tasks/{id}/activities` | 200 with task/comment activity | 200; activity rows returned | **PASS** |
| Notifications | `GET /api/notifications`, unread count, mark read/read-all | 200; notification data and read state updated | 200 for list/count/read-all; assignment/status/comment records visible | **PASS** |
| Dashboard and project analytics | `GET /api/dashboard`, `GET /api/projects/{id}/analytics` | 200 with aggregate data | 200; test project/task counts present | **PASS** |
| Persistence across owner's restart | Login and read pre-restart QA team/tasks | Previously created records remain available | Login passed; team 1 and tasks 1 and 2 returned 200 after restart | **PASS** |
| React CORS | `OPTIONS /api/tasks`, Origin `http://localhost:5173` | 200 with matching allow-origin | HTTP 200; `Access-Control-Allow-Origin: http://localhost:5173` | **PASS** |
| Swagger UI and OpenAPI | `GET /swagger-ui/index.html`, `GET /v3/api-docs` | 200 and valid OpenAPI document | 200; OpenAPI 3.1.0 with 28 paths | **PASS** |

## WebSocket and STOMP results

| Test | Expected | Actual on currently running process | Result |
|---|---|---|---|
| WebSocket handshake at `/ws` | HTTP 101 | HTTP 101 on live MySQL-backed app | **PASS** |
| STOMP CONNECT with owner/member/outsider JWTs | `CONNECTED` for valid JWTs | All three received `CONNECTED` | **PASS** |
| Authorized owner/member project subscriptions | Subscriptions accepted for project members | Both accepted and received project events | **PASS** |
| Unauthorized outsider project subscription | STOMP rejection; no project events | `ERROR: Project access denied`; no project events received | **PASS** |
| Task create/update/status events | Authorized project subscribers receive corresponding event | Owner and member received `TASK_CREATED`, `TASK_UPDATED`, and `TASK_STATUS_CHANGED` | **PASS** |
| Comment event | Project subscribers receive `COMMENT_CREATED` | Owner and member received it | **PASS** |
| Personal notifications for comment/status | Intended user queue receives `NOTIFICATION_CREATED` | Owner `/user/queue/notifications` received both event types | **PASS** |
| Deadline reminder queue event | Owner receives `NOTIFICATION_CREATED` with type `DEADLINE` | Not observed before the bounded STOMP probe ended; durable records appeared afterward | **NOT VERIFIED LIVE** |

The principal-propagation change in `WebSocketConfig` is loaded by the restarted process. Both the live run and the embedded-server integration test confirmed member authorization and outsider rejection.

## Deadline reminder

| Test | Expected | Actual | Result |
|---|---|---|---|
| Automated H2 reminder workflow | Due-today task creates a durable, deduplicated notification; repeated job run does not duplicate it | Passed in the automated integration suite | **PASS (automated)** |
| Live MySQL scheduled reminder | Each assignee of a due-today task receives one durable `DEADLINE` notification | Owner and member each had one matching notification for task 6; created at `2026-12-03T08:27:23.888515Z` and `2026-12-03T08:27:23.966871Z` | **PASS (durable live notification)** |
| Live deadline notification WebSocket frame | Owner queue receives a `DEADLINE` `NOTIFICATION_CREATED` frame | Not observed before the bounded socket probe ended; the durable notification was found later | **NOT VERIFIED LIVE** |

## Automated test result

| Command | Result |
|---|---|
| `mvn "-Dmaven.repo.local=D:/TaskSync/.m2/repository" clean test` | **BUILD SUCCESS** — 12 tests, 0 failures, 0 errors, 0 skipped. Includes Flyway-before-Hibernate validation, assignee regression, REST workflows, reminder deduplication, event-listener tests, and a real embedded WebSocket/STOMP integration test. |

## Documentation checked/updated

- `docs/API_CONTRACT.md` documents the `/ws` handshake and STOMP JWT boundary.
- `docs/WEBSOCKET_CONTRACT.md` documents JWT CONNECT, membership-gated subscriptions, and project/user event destinations.
- Live OpenAPI (`/v3/api-docs`) and Swagger UI responded successfully; Postman collection routes remain aligned with the REST contract.

## Readiness and remaining work

**Ready for frontend integration for the verified REST and real-time workflows.** Live MySQL checks confirmed authenticated STOMP, member-only project subscriptions, task/comment/status events, personal comment/status notification events, and durable scheduled deadline notifications for both assignees. One verification gap remains: a deadline-specific `NOTIFICATION_CREATED` frame was not observed because the deadline notifications were persisted after the bounded STOMP observation ended. The backend remained running throughout; no existing user records were deleted.
