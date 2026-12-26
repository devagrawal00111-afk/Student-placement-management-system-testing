# Student Placement Management System

A Student Placement Management System built with **Java 17+**, **Spring Boot 3.5**, **Spring Security**, **Thymeleaf**, **Maven**, **JDBC**, and **MySQL 8+** (MySQL Connector/J).

Includes both a **Spring Boot Web UI** (default, with signup/login and rate limiting) and the original **interactive console menu** (`--cli`).

## Features

- **Web Authentication (Signup / Login / Logout)**
  - BCrypt password hashing (cost factor 12), session cookies (`HttpOnly`, `SameSite=Lax`, configurable `Secure`), and CSRF protection on all state-changing forms.
  - **Enumeration-safe signup**: never reveals whether an email is already registered (uniform password hashing and generic confirmation message).
  - **Configurable per-IP and per-email rate limiting** on `POST /signup` and `POST /login` returning HTTP `429` with `Retry-After` and a generic retry-later response.
- **Student Management** (Web UI & CLI)
  - Add, list, search by roll number, view detail/eligibility breakdown, update (roll number immutable), and delete (with confirmation).
- **Placement Eligibility Check**
  - Evaluates individual or all students against configurable minimum CGPA and maximum active backlogs, reporting `ELIGIBLE` / `INELIGIBLE` and explaining each failed criterion.
- **Configurable Session Eligibility Criteria**
  - Defaults: Minimum CGPA **`6.50`**, Maximum active backlogs **`0`** (override persistently via env vars or temporarily via `/criteria` or CLI option `7`).

### Student Fields

| Field | Constraints (Java + MySQL) |
| --- | --- |
| `roll_number` | Required, unique, 2–32 chars, letters/digits/`-`/`_`, normalized to uppercase |
| `full_name` | Required, 2–100 chars, no control characters |
| `email` | Required, unique, max 254 chars, valid email format, normalized to lowercase |
| `department` | Required, 2–80 chars, no control characters |
| `graduation_year` | Required, integer `1950`–`2100` |
| `cgpa` | Required, decimal `0.00`–`10.00` (at most 2 decimal places) |
| `active_backlogs` | Required, integer `0` or greater |

## Prerequisites

- **Java 17 or newer**
- **Apache Maven 3.8+**
- **MySQL 8.0+** (or compatible MySQL 8+ server)

## Database Setup

1. Run the schema setup script using a MySQL administrative account:

   ```bash
   mysql -u <ADMIN_USER> -p < sql/setup.sql
   ```

   This creates the `student_placement` database with `students` and `users` tables and all `UNIQUE` / `CHECK` constraints.

2. Create a **least-privilege** application account (do **not** run the application as `root`). Edit [sql/create_app_user.sql.example](sql/create_app_user.sql.example) to replace `<REPLACE_WITH_STRONG_PASSWORD>` with a strong unique password (and restrict the host instead of `'%'` for remote setups), then run it:

   ```bash
   mysql -u <ADMIN_USER> -p < /path/to/your/create_app_user.sql
   ```

   The application account only needs:
   - `SELECT, INSERT, UPDATE, DELETE` on `student_placement.students`
   - `SELECT, INSERT` on `student_placement.users`

## Environment Variables

Configure via environment variables or inject from a secrets manager (see [.env.example](.env.example) for placeholders).

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `SPMS_DB_URL` | Yes | — | MySQL JDBC URL starting with `jdbc:mysql://`. Must **not** contain embedded `user=` or `password=` parameters. |
| `SPMS_DB_USER` | Yes | — | Least-privilege MySQL username (e.g., `spms_app`). |
| `SPMS_DB_PASSWORD` | Yes | — | Password for `SPMS_DB_USER`. |
| `SPMS_MIN_CGPA` | No | `6.50` | Minimum required CGPA (`0.00`–`10.00`, max 2 decimals). |
| `SPMS_MAX_BACKLOGS` | No | `0` | Maximum allowed active backlogs (`0` or greater). |
| `SPMS_SERVER_ADDRESS` | No | `127.0.0.1` | Bind address for the web server (loopback by default). |
| `SPMS_SERVER_PORT` | No | `8080` | HTTP port for the web server. |
| `SPMS_COOKIE_SECURE` | No | `false` | Set to `true` when serving over HTTPS. |
| `SPMS_SIGNUP_RATE_LIMIT_IP_MAX` | No | `10` | Max `POST /signup` requests per IP per window. |
| `SPMS_SIGNUP_RATE_LIMIT_EMAIL_MAX` | No | `3` | Max `POST /signup` requests per email per window. |
| `SPMS_SIGNUP_RATE_LIMIT_WINDOW_SECONDS` | No | `900` | Signup rate-limit window in seconds (15 min). |
| `SPMS_LOGIN_RATE_LIMIT_IP_MAX` | No | `20` | Max `POST /login` requests per IP per window. |
| `SPMS_LOGIN_RATE_LIMIT_EMAIL_MAX` | No | `5` | Max `POST /login` requests per email per window. |
| `SPMS_LOGIN_RATE_LIMIT_WINDOW_SECONDS` | No | `300` | Login rate-limit window in seconds (5 min). |
| `SPMS_TRUST_PROXY_HEADERS` | No | `false` | Set to `true` **only** behind a trusted reverse proxy to read `X-Forwarded-For`. |
| `SPMS_LOG_DIR` | No | `logs` | Directory for rotating redacted diagnostic logs. |

> Never commit real passwords, API keys, or populated `.env` files to version control.

## Build, Test, and Run

```bash
# Compile, run unit tests, and package executable Spring Boot JAR
mvn clean package
```

Export required environment variables (or `source ./.env.local`):

```bash
export SPMS_DB_URL="jdbc:mysql://127.0.0.1:3306/student_placement?sslMode=REQUIRED&allowPublicKeyRetrieval=false&serverTimezone=UTC"
export SPMS_DB_USER="spms_app"
export SPMS_DB_PASSWORD="<REPLACE_WITH_APP_PASSWORD>"
```

Start the **Web UI** (default, `http://127.0.0.1:8080`):

```bash
java -jar target/student-placement-management-system-1.0.0.jar
```

Or run the **interactive console menu**:

```bash
java -jar target/student-placement-management-system-1.0.0.jar --cli
```

## Security Notes

- **Parameterized SQL**: All database queries use `PreparedStatement`; user input is never concatenated into SQL.
- **Resource management**: All `Connection`, `PreparedStatement`, and `ResultSet` objects use try-with-resources.
- **Defense in depth**: Field constraints are validated in Java (`StudentValidator`, `AuthService`) and enforced in MySQL (`UNIQUE` and `CHECK` constraints).
- **Least privilege**: Runs with a table-scoped DML MySQL account (`spms_app`), never `root`.
- **Rate limiting**: Bounded, thread-safe in-memory sliding-window limiters (`SlidingWindowRateLimiter`) protect `POST /signup` and `POST /login` per IP and per normalized email (keys are SHA-256 hashed in memory). Exceeding limits returns HTTP `429` with `Retry-After` and a generic retry-later response.
- **Strict headers & CSP**: `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff`, `Referrer-Policy: no-referrer`, and `Content-Security-Policy` with `default-src 'self'; script-src 'self'; style-src 'self'`.
- **Safe error handling & redacted logs**: Stack traces, SQL statements, hostnames, DB names, file paths, and credentials are never shown to users. Diagnostic logs are written to rotating files (`logs/spms-%g.log`, gitignored) with `LogRedactor` scrubbing JDBC URLs, secret pairs, emails, and newlines.
- **Note on multi-instance deployments**: The in-memory rate limiter is per JVM instance; for multi-node deployments, back rate limiting with a shared store (e.g., Redis) or edge proxy.
