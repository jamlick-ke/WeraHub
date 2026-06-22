# Wera Hub — Developer Guide

This guide explains the architecture, modules, and coding standards for contributors. For setup and
run instructions see [`README.md`](README.md).

## 1. High-level architecture

Wera Hub is a server-rendered **Spring Boot** application. It packages an embedded Tomcat server into
a runnable JAR. The HTTP endpoints are plain Jakarta servlets that Spring Boot registers with the
embedded container (see `app.WebConfig`). There is **no front-end build step**: the pages under
`src/main/resources/static` are static HTML with inline CSS/JS that submit ordinary form `POST`s to
the servlets.

```
Browser (static HTML/JS)
      │  HTTP form POST/GET
      ▼
Spring Boot / embedded Tomcat    ← app.WerahubApplication boots the context
      ▼
filter.SecurityFilter            ← response headers + same-origin CSRF check (all paths)
      ▼
controller.*Servlet              ← request parsing, validation, redirects
      ▼
Util.*                           ← cross-cutting helpers (config, db, validation, hashing, throttling)
      ▼
HikariCP DataSource (Spring)     ← pooled JDBC connections, bridged into Util.Database
      ▼
Oracle Database (JEFF schema)    ← via ojdbc11 / JDBC
```

See the rendered diagrams in [`docs/diagrams/`](docs/diagrams):

| Diagram | File |
| --- | --- |
| System architecture | `docs/diagrams/architecture.png` |
| Login request/response cycle | `docs/diagrams/login-sequence.png` |
| Gig posting data flow | `docs/diagrams/gig-posting-flow.png` |
| Database ER | `docs/diagrams/er-diagram.png` |

The `.puml` sources sit next to the images; regenerate with
`java -jar plantuml.jar -tpng docs/diagrams/*.puml`.

## 2. Project layout

```
.
├── src/main/java/
│   ├── app/                     # Spring Boot wiring
│   │   ├── WerahubApplication.java  # @SpringBootApplication entry point
│   │   ├── WebConfig.java           # registers servlets + filter, welcome redirect
│   │   └── DataSourceBridge.java    # injects Spring DataSource into Util.Database
│   ├── controller/              # HttpServlet endpoints
│   │   ├── RegisterServlet.java
│   │   ├── LoginServlet.java
│   │   ├── ForgotPasswordServlet.java
│   │   ├── PostCasualGigServlet.java
│   │   └── PostGigServlet.java
│   ├── filter/
│   │   └── SecurityFilter.java  # security headers + CSRF same-origin guard
│   └── Util/                    # stateless helpers (no servlet dependencies)
│       ├── AppConfig.java       # env/system-property configuration (fallback)
│       ├── Database.java        # JDBC connection factory (pool-aware)
│       ├── InputValidator.java  # input parsing/validation -> Optional
│       ├── PasswordUtil.java    # PBKDF2 hashing + legacy verification
│       └── LoginRateLimiter.java# in-memory login throttling
├── src/main/resources/
│   ├── application.properties   # server + datasource configuration
│   └── static/                  # static pages (login, register, dashboards, ...)
├── src/test/java/               # JUnit 5 + Mockito tests
├── database/                    # schema.sql + migration notes
├── docs/diagrams/               # PlantUML sources + rendered PNGs
└── pom.xml                      # spring-boot-starter-parent
```

> The project uses the standard Maven layout. Servlets are registered as Spring beans in
> `app.WebConfig` (via `ServletRegistrationBean`/`FilterRegistrationBean`), which replaces the old
> `WEB-INF/web.xml`.

## 3. Module responsibilities

### controller
Each servlet handles one endpoint and follows the same shape:
1. `request.setCharacterEncoding("UTF-8")`.
2. Parse + validate parameters via `InputValidator` into a small immutable form object.
3. On invalid input, redirect back with an `?error=...` query parameter (the static pages turn these
   into user-facing banners).
4. On valid input, run a single parameterized SQL statement through a `Util.Database` connection in a
   try-with-resources block.
5. Catch `SQLException`, log via `HttpServlet.log`, and redirect with a generic `server_unavailable`
   message (never leak stack traces to users).

`LoginServlet` additionally consults `LoginRateLimiter` and routes to the worker vs enterprise
dashboard based on `WH_ENTERPRISES` membership.

### filter.SecurityFilter
Mapped to `/*`. Adds security headers to every response and, for `POST`, rejects requests whose
`Origin`/`Referer` host does not match the request host (returns `403`). Requests with no origin
information are allowed so non-browser clients and tests are unaffected.

### app (Spring Boot)
- `WerahubApplication` — `@SpringBootApplication` entry point; runs the embedded Tomcat server.
- `WebConfig` — registers each servlet at its URL and the `SecurityFilter` on `/*`, and redirects
  `/` to `login.html` (the former `welcome-file`).
- `DataSourceBridge` — a `@Component` that receives the Spring-managed HikariCP `DataSource` and
  installs it on `Util.Database`, so the servlets get pooled connections without being rewritten.

### Util
Pure, framework-free helpers so they are trivially unit-testable:
- `AppConfig` — resolves config from system property → env var → default (the no-DataSource fallback).
- `Database` — `getConnection()` factory; returns pooled connections from the injected Spring
  `DataSource`, falling back to `DriverManager` + `AppConfig` when none is set (e.g. in tests).
- `InputValidator` — returns `Optional` so callers compose validation declaratively; enforces length
  bounds, email/phone formats, numeric ranges, and money scale.
- `PasswordUtil` — salted PBKDF2-SHA256 with constant-time comparison; verifies legacy formats and
  reports when a stored hash `needsRehash`.
- `LoginRateLimiter` — thread-safe, clock-injectable counter with a shared singleton (`SHARED`).

## 4. Coding standards

- **Java 17**. Keep lines reasonable, 4-space indentation, and group imports.
- **Validation at the boundary.** Never trust request parameters; parse them through `InputValidator`
  and fail closed.
- **SQL only via `PreparedStatement`** with bound parameters. No string concatenation of user input.
- **Resources** are always managed with try-with-resources.
- **Errors**: log server-side, redirect users to a friendly message. Do not print stack traces to the
  response.
- **Comments** describe non-obvious intent, not the diff. Prefer clear names over narration.
- **Tests** must not require external infrastructure; cover the validation/security branches that run
  before any DB call, and use Mockito for servlet/filter request-response interactions.

## 5. Adding a new endpoint (checklist)

1. Create `controller/MyServlet.java` following the shape above.
2. Register it in `WEB-INF/web.xml` (`<servlet>` + `<servlet-mapping>`).
3. Reuse `InputValidator` / `Database` / `PasswordUtil`; add new validators to `InputValidator` if
   needed (with tests).
4. Add a JUnit test under `src/test/java/controller/` for the validation/redirect path.
5. Update `README.md` / diagrams if the data flow changes.

## 6. Migration: token-based password reset

The current `ForgotPasswordServlet` is an **unauthenticated** reset (anyone who knows an email can set
a new password). Recommended hardening:

1. Add a `WH_PASSWORD_RESETS` table: `EMAIL`, `TOKEN_HASH`, `EXPIRES_AT`, `USED`.
2. Split the flow into two endpoints:
   - *Request reset*: validates the email exists, generates a random token, stores its hash, and
     emails the raw token link. Always responds with a neutral "if the email exists…" message to
     avoid account enumeration.
   - *Confirm reset*: validates the token (unexpired, unused, hash match) before updating the
     password via the existing PBKDF2 path, then marks the token used.
3. Keep the PBKDF2 update logic; only the authorization in front of it changes.

This is additive and backward compatible at the data layer (new table only). The UI
`forgot_password.html` would be split into a "request" and a "set new password" step.

## 7. Migration: connection pooling

`Util.Database.getConnection()` currently delegates to `DriverManager`. To introduce pooling without
touching any servlet:
1. Add a pooled `DataSource` (e.g. HikariCP) or a container JNDI resource.
2. Change `Database.getConnection()` to return `dataSource.getConnection()`.
3. No servlet changes required — they already call `Database.getConnection()`.
