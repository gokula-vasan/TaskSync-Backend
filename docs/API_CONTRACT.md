# TaskSync API contract

Base URL: `http://localhost:8080/api`. All JSON fields are camelCase. Dates are ISO-8601 calendar dates (`YYYY-MM-DD`); instants are UTC ISO-8601 (`...Z`). Protected endpoints use `Authorization: Bearer <accessToken>`. Registration/login and Swagger/OpenAPI routes are public. The `/ws` HTTP upgrade is allowed so STOMP can connect; a valid JWT is still required in the STOMP `CONNECT` frame (see [WEBSOCKET_CONTRACT.md](WEBSOCKET_CONTRACT.md)).

Successful response envelope: `{ "success": true, "message": "...", "data": ... }`. Error envelope: `{ "success": false, "message": "...", "errorCode": "...", "errors": {}, "timestamp": "...Z" }`. Collections are returned as arrays in `data`; pagination is not currently implemented.

## Authentication and users

| Method and path | Request | Response and permission |
|---|---|---|
| POST `/auth/register` | `{name:string,email:string,password:string}`; name max 100, email valid, password 8–72 chars | 201 public user `{id,name,email}`; duplicate email 409. Public. |
| POST `/auth/login` | `{email:string,password:string}` | 200 `{accessToken,tokenType:"Bearer",expiresIn:number,user:{id,name,email}}`; invalid credentials 401. `expiresIn` is seconds and comes from `JWT_EXPIRATION_SECONDS`. Public. |
| GET `/auth/me` | — | 200 public user `{id,name,email}`. Authenticated. |
| GET `/users/search?q=string` | required `q`, max 100 chars | 200 up to 20 public user records; caller excluded. Authenticated. |
| PUT `/users/me` | `{name:string}`; nonblank, max 100 | 200 public user. Authenticated. |

## Teams

| Method and path | Request | Response and permission |
|---|---|---|
| POST `/teams` | `{name:string,description?:string}` | 201 team; creator is assigned `TEAM_OWNER`. |
| GET `/teams` | — | 200 teams caller belongs to. |
| GET `/teams/{teamId}` | — | 200 team; any team member. |
| PUT `/teams/{teamId}` | `{name,description?}` | 200 team; owner only. |
| DELETE `/teams/{teamId}` | — | 204; owner only. |
| GET `/teams/{teamId}/members` | — | 200 `{userId,name,email,role}` list; team members. |
| POST `/teams/{teamId}/members` | `{userId:number}` | 201 member with `TEAM_MEMBER`; owner only; duplicate 409. |
| PATCH `/teams/{teamId}/members/{userId}/role` | `{role:"TEAM_OWNER"|"TEAM_LEADER"|"TEAM_MEMBER"}` | 200 updated membership; owner only. Last owner cannot be demoted. |
| DELETE `/teams/{teamId}/members/{userId}` | — | 204; owner only. Last owner and self-removal are rejected. |
| GET `/teams/{teamId}/projects` | — | 200 project list including completion percentage; team members. |

Team roles are stored per team: `TEAM_OWNER`, `TEAM_LEADER`, `TEAM_MEMBER`. Owners manage team membership and roles. Owners and leaders create, update, and delete projects and create, assign, and delete tasks. Members can read team projects and update task fields/status only for tasks assigned to them; project membership is always checked server-side.

## Projects

| Method and path | Request | Response and permission |
|---|---|---|
| POST `/projects` | `{teamId:number,name:string,description?:string,status?:ProjectStatus,startDate?:date,deadline?:date}` | 201 project; owner/leader of team. |
| GET `/projects` | — | 200 projects for caller's teams. |
| GET `/projects/{projectId}` | — | 200 project; team member. |
| PUT `/projects/{projectId}` | same fields as create (teamId is required by current request DTO; URL project team remains authoritative) | 200 updated project; owner/leader. |
| DELETE `/projects/{projectId}` | — | 204; owner/leader. |

Project response fields: `{id,teamId,name,description,status,startDate,deadline,completionPercentage,createdBy,createdAt}`. Completion is completed-task count divided by total tasks, rounded to a whole percent; an empty project is 0%. Status values: `PLANNED`, `IN_PROGRESS`, `COMPLETED`, `ON_HOLD`.

## Tasks, comments, and activity

Task response: `{id,projectId,title,description,status,priority,dueDate,assignees:[{id,name}],version,createdAt,updatedAt}`. Task statuses: `TODO`, `IN_PROGRESS`, `IN_REVIEW`, `COMPLETED`. Priorities: `LOW`, `MEDIUM`, `HIGH`, `URGENT`.

| Method and path | Request | Response and permission |
|---|---|---|
| POST `/tasks` | `{projectId:number,title:string,description?:string,priority?:TaskPriority,dueDate?:date,assigneeIds?:number[]}` | 201 task; owner/leader; all assignees must belong to its team. |
| GET `/projects/{projectId}/tasks` | optional query `status`, `priority`, `search` | 200 filtered task array; team member. |
| GET `/tasks/{taskId}` | — | 200 task; team member. |
| GET `/tasks/my-tasks` | — | 200 tasks assigned to caller. |
| PUT `/tasks/{taskId}` | `{title:string,description?:string,priority?:TaskPriority,dueDate?:date,version:number}` | 200 task; owner/leader or assigned member; stale version 409. |
| PATCH `/tasks/{taskId}/status` | `{status:TaskStatus,version:number}` | 200 task; owner/leader or assigned member; stale version 409. |
| PATCH `/tasks/{taskId}/assignees` | `{assigneeIds:number[],version:number}` | 200 task; owner/leader; every assignee must be a current team member; stale version 409. |
| DELETE `/tasks/{taskId}` | — | 204; owner/leader. |
| POST `/tasks/{taskId}/comments` | `{body:string}`; nonblank, max 4000 | 201 comment; project member. |
| GET `/tasks/{taskId}/comments` | — | 200 comments; project member. |
| PUT `/comments/{commentId}` | `{body:string}` | 200 comment; author only. |
| DELETE `/comments/{commentId}` | — | 204; author only. |
| GET `/tasks/{taskId}/activities` | — | 200 activity records; project member. |

Activity records cover task create/update/assignment/status and comment add/update/delete, plus team member add/remove. Task mutation payloads must carry the current optimistic-lock `version`; successful entity updates increment it. Stale versions and concurrent optimistic-lock failures return 409.

## Notifications and analytics

| Method and path | Request | Response and permission |
|---|---|---|
| GET `/notifications` | — | 200 caller's notifications `{id,type,message,resourceId,createdAt,readAt}`. |
| GET `/notifications/unread-count` | — | 200 `{count:number}`. |
| PATCH `/notifications/{notificationId}/read` | — | 200 notification view. Owner only. |
| PATCH `/notifications/read-all` | — | 200 `{updated:number}`. Caller only. |
| GET `/dashboard` | — | 200 authorized aggregate: `totalTeams,totalProjects,totalTasks,completedTasks,pendingTasks,inProgressTasks,overdueTasks,tasksByStatus,tasksByPriority,memberWorkload`. |
| GET `/projects/{projectId}/analytics` | — | 200 `{projectId,totalTasks,completedTasks,completionPercentage,tasksByStatus,tasksByPriority}`; project team member. |

Dashboard task counts include only projects in teams the caller belongs to. `pendingTasks` is total minus completed. Overdue excludes completed tasks. Member workload is limited to members and projects visible to the caller.

Assignment notifications are stored for newly assigned users; status-change and comment-created notifications go to task assignees other than the actor. A UTC 08:00 scheduled job notifies assignees about tasks due that UTC date; unique dedupe keys prevent repeated notifications for the same task/user/date. Notifications are durable in MySQL. Mark-as-read does not remove them.

## Status codes and workflow

Common statuses: 200 success, 201 created, 204 deleted, 400 invalid/validation request, 401 missing/invalid/expired authentication, 403 denied, 404 not found, 409 duplicate/stale/last-owner conflict, 500 unexpected failure. Validation errors name the rejected fields in `errors`; malformed JSON/enums use `INVALID_REQUEST`.

Example workflow: register and login → create team → add registered members → create a project → create and assign a task → member changes status using the current version → add comments → refresh dashboard/notifications. After a WebSocket reconnect, refetch authorized REST resources to synchronize state.
