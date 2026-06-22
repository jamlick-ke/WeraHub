# Changelog

All notable changes from the improvement pass are listed here. The format is loosely based on
[Keep a Changelog](https://keepachangelog.com/).

## [Unreleased]

### Changed
- **Migrated to Spring Boot 3.3.x.** The application is now a self-contained, runnable JAR with an
  embedded Tomcat server instead of a WAR deployed to an external container. `pom.xml` inherits from
  `spring-boot-starter-parent` for dependency management. New `app` package wires everything up:
  `WerahubApplication` (entry point), `WebConfig` (registers the servlets and `SecurityFilter`,
  replacing `WEB-INF/web.xml`, and redirects `/` → `login.html`), and `DataSourceBridge`.
- **Connection pooling via HikariCP.** `Util.Database` now borrows pooled connections from the
  Spring-managed `DataSource` (configured in `application.properties`), falling back to a direct
  `DriverManager` connection when no pool is present (e.g. in unit tests). The pool is configured not
  to open connections at startup, so the app boots without a database.
- **Standard Maven layout.** Sources moved under `src/main/java`; static pages moved to
  `src/main/resources/static`; configuration added in `src/main/resources/application.properties`.

### Security
- **Removed the hardcoded database password** that was a default in `Util.AppConfig`. Credentials are
  now supplied exclusively via environment variables / `application.properties`; the in-source
  default password is empty. Rotate any previously-committed credential.

### Fixed
- **Login now routes to the correct dashboard.** Enterprise administrators are sent to
  `enterprise_dashboard.html`; workers continue to `personal_dashboard.html`. Previously every user
  was redirected to the personal dashboard.
- **Disabled the broken "My Professional Profile" form** on the personal dashboard. It posted to a
  non-existent `UpdateProfileServlet` (HTTP 404); it is now a clearly-labelled, non-submitting
  preview pending a real backend.

### Added
- **`filter.SecurityFilter`** — adds `X-Content-Type-Options`, `X-Frame-Options: DENY`,
  `Referrer-Policy`, and a `Content-Security-Policy` to every response, and rejects cross-origin
  `POST` requests (token-less CSRF mitigation). Registered as a Spring bean in `app.WebConfig`.
- **`Util.LoginRateLimiter`** — best-effort in-memory login throttling (5 attempts → 15-minute
  lockout). This makes the lockout / remaining-attempt messaging already present in `login.html`
  functional instead of cosmetic. A successful login or password reset clears the counter.
- **`Util.Database`** — centralized JDBC connection factory; now pool-aware (HikariCP via Spring).
- **Tests**: `LoginRateLimiterTest`, `AppConfigTest`, `SecurityFilterTest`, `RegisterServletTest`,
  `LoginServletTest`, plus expanded `InputValidatorTest` and `PasswordUtilTest` (9 → 30 tests).
- **Docs**: rewritten `README.md`, new `DEVELOPER_GUIDE.md`, and PlantUML diagrams (architecture,
  login sequence, gig-posting data flow, ER) under `docs/diagrams/`.

### Changed
- **Refactored all five servlets** to obtain connections via `Util.Database` and rely on JDBC 4
  driver auto-registration, removing the duplicated `Class.forName(...)` + `DriverManager` boilerplate
  from every servlet.

### Removed
- **Stale `dist/` build artifacts** (checked-in generated HTML/`web.xml`).

### Security / known limitations (documented, not yet changed)
- `ForgotPasswordServlet` remains an unauthenticated reset; a token-based migration plan is documented
  in `DEVELOPER_GUIDE.md`.
- Login throttling is per-JVM (not clustered).
- No JDBC connection pooling yet (single seam identified in `Util.Database`).
