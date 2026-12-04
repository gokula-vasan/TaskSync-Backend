# TaskSync backend

Java 27 / Spring Boot 4.2.0 backend for the TaskSync collaborative task manager. This repository section is backend-only.

## Prerequisites and database

Install JDK 27, Maven 3.10.2 (or compatible), and MySQL 8. Create database and least-privilege user:

```sql
CREATE DATABASE tasksync_db CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
CREATE USER 'tasksync'@'localhost' IDENTIFIED BY 'choose-a-local-password';
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, ALTER, INDEX, REFERENCES ON tasksync_db.* TO 'tasksync'@'localhost';
```

The backend includes Spring Boot's Flyway starter and the Flyway MySQL module. Flyway reads `classpath:db/migration`, validates and applies versioned migrations during startup, before Hibernate validates the schema. Hibernate remains set to `ddl-auto: validate`; Flyway clean is disabled. Set process environment variables before running; Spring Boot does not load `.env` automatically. `backend/.env.example` lists required database, JWT and frontend origin settings plus optional server port. For a VS Code PowerShell terminal:

```powershell
$env:DB_URL='jdbc:mysql://localhost:3306/tasksync_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
$env:DB_USERNAME='tasksync'
$env:DB_PASSWORD='your-local-password'
$env:JWT_SECRET='replace-with-at-least-32-random-bytes'
$env:JWT_EXPIRATION_SECONDS='3600'
$env:FRONTEND_ORIGIN='http://localhost:5173'
```

Generate a secret with `openssl rand -base64 48`. Never commit credentials. JWT startup fails if the secret is shorter than 32 bytes.

## Run and verify

From repository root:

```powershell
cd backend
mvn spring-boot:run
mvn clean compile
mvn clean test
```

Tests use H2 in an isolated in-memory database, apply the same V1–V3 Flyway migrations, validate the resulting schema with Hibernate, and do not touch the development MySQL database. For a regular local run, database credentials and database creation must be configured first. Swagger UI is `http://localhost:8080/swagger-ui/index.html`; live OpenAPI JSON is `http://localhost:8080/v3/api-docs`. The checked-in `docs/openapi.json` is exported from the live Springdoc endpoint after startup.

The API base URL is `http://localhost:8080/api`. Register/login at `/auth/register` and `/auth/login`, then send `Authorization: Bearer <accessToken>` for protected endpoints. Import `docs/TaskSync.postman_collection.json` into Postman. Complete request/response shapes, enums, error codes, permissions, and workflows are in [docs/API_CONTRACT.md](docs/API_CONTRACT.md). Database history is in [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md); STOMP behavior is in [docs/WEBSOCKET_CONTRACT.md](docs/WEBSOCKET_CONTRACT.md).

Live and automated verification status is recorded in [docs/BACKEND_TEST_REPORT.md](docs/BACKEND_TEST_REPORT.md). After backend security or API changes, restart the running Spring Boot process before repeating live checks.

## Implemented functionality

- JWT registration/login/profile, BCrypt hashing, REST security, error JSON and CORS.
- User search/profile; team, role and member management with last-owner protections.
- Project and task CRUD, team-level access checks, task assignments, filtering and optimistic locking.
- Comments, audit activity, dashboard and project analytics.
- Durable assignment/status/comment/deadline notifications with deduplication.
- STOMP JWT CONNECT and authorized subscriptions; project and personal notification events are sent only after transaction commit.
- Flyway migrations V1–V3, Swagger/OpenAPI, Postman collection, H2 integration tests.

## Troubleshooting

- **Maven local repo path:** if Maven tries writing into an inaccessible `C:\.m2`, use `mvn "-Dmaven.repo.local=D:/TaskSync/.m2/repository" <goal>`.
- **Database connection:** check MySQL is running, `tasksync_db` exists, and DB environment variables match the local account.
- **Schema validation:** confirm the `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD` values are available in the same terminal that starts Maven. Flyway startup messages should show validation and migration to the latest version before Hibernate validation. Existing databases that already contain tables but have no `flyway_schema_history` need their current schema reviewed before selecting a Flyway baseline; do not baseline blindly or edit a migration that has already been deployed.
- **Browser CORS/WebSocket:** REST and WebSocket handshakes use the same required `FRONTEND_ORIGIN` value. Set it to the frontend's exact origin in each environment.
