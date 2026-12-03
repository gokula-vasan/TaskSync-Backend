# TaskSync database schema

Flyway applies ordered migrations in `backend/src/main/resources/db/migration`. Existing migrations are immutable after deployment; changes are introduced in later migrations. Hibernate uses `ddl-auto: validate`, and timestamps use UTC (`hibernate.jdbc.time_zone=UTC`). The integration test profile uses an isolated in-memory H2 database and disables Flyway; it never connects to the development MySQL database.

| Table | Main data and constraints |
|---|---|
| `users` | BIGINT identity key, public name/email, BCrypt hash, creation time; unique email. |
| `teams` | Name/description, creator user FK, timestamp. |
| `team_members` | Team/user FKs, role, joined time; unique `(team_id,user_id)`, indexed through constraint. |
| `projects` | Team FK, name/description/status/date range, creator FK, timestamp; team index. |
| `tasks` | Project FK, title/description/status/priority/due date, optimistic version, creator and timestamps; project/status indexes. |
| `task_assignees` | Task/user FKs; unique `(task_id,user_id)`, assignee user index. |
| `comments` | Task/author FKs, body and created/updated instants; task index. |
| `notifications` | User FK, type/message/resource ID, created/read instants; `(user_id,read_at)` index; nullable unique dedupe key. |
| `activity_logs` | Nullable task FK for team-level records, actor user FK, action/resource type/resource ID/timestamp; `(task_id,created_at)` index. |

Deleting a team cascades memberships and projects; deleting a project cascades tasks; deleting a task cascades assignments, comments, and task activity. User attribution references restrict accidental user deletion. Notification `resource_id` is polymorphic and is intentionally not a foreign key.

## Migration inventory

- `V1__init.sql`: creates the nine core tables and their original foreign keys/indexes.
- `V2__notification_deduplication_and_general_activity.sql`: adds a nullable unique notification dedupe key and permits activity rows without a task so team member events can be recorded.

Migrations are exercised against the isolated H2 integration-test database. The test profile applies the same migrations before Hibernate schema validation. A configured MySQL 8 connection is still required to verify these migrations against MySQL itself.

- `V3__task_due_date_index.sql`: adds an index used by the daily due-today reminder query.
