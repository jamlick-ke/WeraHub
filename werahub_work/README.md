# Wera Hub

Wera Hub is a **Spring Boot** web application for worker registration, login, local gig posting, and
enterprise gig posting. It is built as a self-contained, runnable JAR with an embedded Tomcat
server. The HTTP endpoints are implemented as Jakarta servlets that Spring Boot registers and runs;
Spring Boot also owns dependency management, configuration, and the connection-pooled datasource.

## Tech stack

- Java 17+
- Spring Boot 3.3.x (embedded Tomcat, `spring-boot-starter-web`)
- Jakarta Servlet 6 (servlets registered as Spring beans)
- Spring JDBC + HikariCP connection pool
- Maven (executable JAR via `spring-boot-maven-plugin`)
- Oracle Database via `ojdbc11`
- JUnit 5 + Mockito (`spring-boot-starter-test`) for unit tests

## Architecture at a glance

![System architecture](docs/diagrams/architecture.png)

Requests flow `Browser → Spring Boot (embedded Tomcat) → SecurityFilter → controller servlet → Util
helpers → Oracle`. The static HTML pages (served by Spring Boot from `src/main/resources/static`)
submit plain form POSTs; there is no SPA/build step for the front end. See
[`DEVELOPER_GUIDE.md`](DEVELOPER_GUIDE.md) for a module-by-module breakdown and the
[`docs/diagrams/`](docs/diagrams) folder for the data-flow, login request/response, and ER diagrams.

## Local setup

1. Install Java 17 and Maven 3.9+ (or use the bundled Maven wrapper).
2. Create an Oracle schema/user for the application. Do not use `SYSTEM` for application traffic.
3. Copy `.env.example` and export the values into your shell or container configuration. Spring Boot
   reads them through `application.properties` (`spring.datasource.*`):

   ```bash
   export WERAHUB_DB_URL="jdbc:oracle:thin:@localhost:1521:xe"
   export WERAHUB_DB_USER="JEFF"
   export WERAHUB_DB_PASSWORD="change-me"
   ```

   On Windows PowerShell:

   ```powershell
   $env:WERAHUB_DB_URL = "jdbc:oracle:thin:@localhost:1521:xe"
   $env:WERAHUB_DB_USER = "JEFF"
   $env:WERAHUB_DB_PASSWORD = "change-me"
   ```

   The datasource is configured in `src/main/resources/application.properties`, which references
   these variables with safe local defaults. **Always set `WERAHUB_DB_PASSWORD` in production** — the
   default is an empty string and no password is hardcoded in source.

4. Build and test:

   ```bash
   mvn clean verify
   ```

5. Run the application (embedded Tomcat on port 8080):

   ```bash
   mvn spring-boot:run
   # or, after `mvn clean package`:
   java -jar target/werahub.jar
   ```

## Environment variables

| Variable | Required | Default | Purpose |
| --- | --- | --- | --- |
| `WERAHUB_DB_URL` | recommended | `jdbc:oracle:thin:@localhost:1521:xe` | Oracle JDBC URL |
| `WERAHUB_DB_USER` | recommended | `JEFF` | Application DB user |
| `WERAHUB_DB_PASSWORD` | **yes** | `""` (empty) | Application DB password |

## Running locally

Start the app with `mvn spring-boot:run` (or `java -jar target/werahub.jar`) and open:

```text
http://localhost:8080/
```

The root path redirects to `login.html`. The app starts even when Oracle is unreachable — JDBC
connections are created lazily on the first request that needs the database.

### Quick start without Oracle (H2 dev profile)

If you do not have an Oracle database, activate the `dev` profile to use an embedded H2 database
that creates all tables automatically on startup:

```bash
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

The H2 web console is available at `http://localhost:8080/h2-console` (JDBC URL:
`jdbc:h2:mem:werahub`, user `sa`, no password). Data lives only in memory and resets on restart.

Workers land on `personal_dashboard.html` after login; enterprise administrators land on
`enterprise_dashboard.html` (routing is based on whether the account administers an enterprise).

## Database

Use [`database/schema.sql`](database/schema.sql) for a fresh Oracle schema and
[`database/migration-notes.md`](database/migration-notes.md) for an overview of each table. The
servlet layer uses these tables (unqualified names, resolved against the default schema of the
connected DB user):

- `WH_USERS`: `EMAIL`, `FULL_NAME`, `PASSWORD`, `NATIONAL_ID`, `PHONE`, `LOCATION`, `ROLE`
- `WH_ENTERPRISES`: `ENTERPRISE_ID`, `COMPANY_NAME`, `ADMIN_EMAIL`
- `WH_CASUAL_GIGS`: `EMPLOYER_EMAIL`, `GIG_TITLE`, `GIG_DESCRIPTION`, `WORKERS_NEEDED`,
  `PAY_PER_HEAD`, `LOCATION_MODE`, `TARGET_LOCATION`, `POSTER_TYPE`, `ENTERPRISE_ID`

![ER diagram](docs/diagrams/er-diagram.png)

## Security

- **Credentials** are read from environment variables / JVM system properties and are never stored in
  source code.
- **Passwords** are stored using salted PBKDF2-SHA256 (`Util.PasswordUtil`). Legacy unsalted SHA-256
  and plain-text rows are accepted only for backward compatibility and are rehashed after a
  successful login.
- **SQL** access is exclusively through `PreparedStatement` parameters (no string concatenation of
  user input).
- **Security headers** (`X-Content-Type-Options`, `X-Frame-Options: DENY`, `Referrer-Policy`, and a
  `Content-Security-Policy`) are applied to every response by `filter.SecurityFilter`.
- **CSRF**: the same filter rejects cross-origin `POST`s by comparing the `Origin`/`Referer` header
  against the request host. This is a token-less mitigation suited to the static HTML forms.
- **Login throttling**: `Util.LoginRateLimiter` provides best-effort, in-memory brute-force
  protection. After 5 consecutive failures for an email the account is locked for 15 minutes, and the
  login page surfaces the remaining-attempt / lockout messages. State is per-JVM and resets on
  redeploy — see the roadmap for the durable replacement.
- **Errors** are logged through the servlet container (`HttpServlet.log`) instead of being shown to
  users.

## Testing

All tests run with a single command and **do not require a database** (validation and security paths
short-circuit before any JDBC call):

```bash
mvn test
```

Coverage includes `InputValidator`, `PasswordUtil`, `AppConfig`, `LoginRateLimiter`, the
`SecurityFilter` CSRF/header logic, and the servlet validation/redirect paths.

## Useful commands

```bash
mvn test            # run unit tests
mvn spring-boot:run # run the app locally (embedded Tomcat)
mvn clean package   # build the executable target/werahub.jar
mvn clean verify    # full build + tests
java -jar target/werahub.jar   # run the packaged app
mvn spring-boot:run -Dspring-boot.run.profiles=dev  # run with H2 (no Oracle needed)
```

To regenerate the diagrams after editing the `.puml` sources:

```bash
java -jar plantuml.jar -tpng docs/diagrams/*.puml
```

## Roadmap / known limitations

- **Password reset is unauthenticated.** `ForgotPasswordServlet` lets anyone set a new password for a
  known email. This is retained for now but should be replaced with an emailed, time-limited reset
  token. See [`DEVELOPER_GUIDE.md`](DEVELOPER_GUIDE.md#migration-token-based-password-reset).
- **Profile editing is a UI preview only.** The "My Professional Profile" form on the personal
  dashboard is intentionally disabled (no backing servlet yet).
- **Login throttling is in-memory** and not shared across nodes.

## Project notes

Build from Maven and run the executable `target/werahub.jar`. The historical `dist/` artifacts were
removed; do not reintroduce generated `.class`/`.jar` files into source control (`.gitignore` covers
them).
