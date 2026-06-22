# Wera Hub Database Notes

The application uses unqualified table names (`WH_USERS`, `WH_ENTERPRISES`, `WH_CASUAL_GIGS`), so they resolve against the default schema of the connected database user. On Oracle, connect as the schema owner (e.g. `JEFF`); on H2, the tables are created automatically when the `dev` profile is active.

## Tables

### `WH_USERS`

Stores user login/profile records.

Important columns:

- `EMAIL`: primary key and login identifier.
- `FULL_NAME`: worker name or enterprise display name.
- `PASSWORD`: PBKDF2 password hash. Existing plain-text or legacy SHA-256 values still work temporarily and are rehashed after successful login.
- `NATIONAL_ID`: national ID or business registration value from the registration form.
- `PHONE`: phone number.
- `LOCATION`: base location.
- `ROLE`: `WORKER` or `ENTERPRISE`.

### `WH_ENTERPRISES`

Links an enterprise account to the user who administers it.

Important columns:

- `ENTERPRISE_ID`: generated primary key.
- `COMPANY_NAME`: enterprise display name.
- `ADMIN_EMAIL`: references `WH_USERS.EMAIL`.
- `BUSINESS_REGISTRATION_NUMBER`: optional business registration value.

### `WH_CASUAL_GIGS`

Stores both personal dashboard casual gigs and enterprise dashboard postings.

Important columns:

- `GIG_ID`: generated primary key.
- `EMPLOYER_EMAIL`: references `WH_USERS.EMAIL`.
- `GIG_TITLE`, `GIG_DESCRIPTION`: job details.
- `WORKERS_NEEDED`: required headcount.
- `PAY_PER_HEAD`: amount per worker.
- `LOCATION_MODE`: `CURRENT_GPS`, `CUSTOM_TARGET`, `CASUAL_ENTERPRISE`, or `EMPLOYABLE`.
- `TARGET_LOCATION`: neighborhood/location text.
- `POSTER_TYPE`: `INDIVIDUAL` or `ENTERPRISE`.
- `ENTERPRISE_ID`: nullable reference to `WH_ENTERPRISES`.
- `STATUS`: `OPEN`, `ASSIGNED`, `COMPLETED`, or `CANCELLED`.

## New Database Setup

Run:

```sql
@database/schema.sql
```

Use an application-scoped DB user and configure the web app with:

```text
WERAHUB_DB_URL
WERAHUB_DB_USER
WERAHUB_DB_PASSWORD
```

## Existing Database Migration

If tables already exist, compare them with `database/schema.sql`.

Minimum required changes:

- Ensure `WH_USERS.PASSWORD` is at least `VARCHAR2(255)` so PBKDF2 hashes fit.
- Ensure `WH_USERS.EMAIL` is unique or primary key.
- Ensure `WH_CASUAL_GIGS` has all columns inserted by the servlets.
- Replace hard-coded `SYSTEM` access with a restricted application user.

Password migration is automatic for login rows: when a user successfully logs in with an old plaintext or legacy SHA-256 value, the application rewrites `WH_USERS.PASSWORD` as PBKDF2.
