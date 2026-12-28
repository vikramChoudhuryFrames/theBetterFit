# Design 01: Accounts

## Objective and architecture
Session-based authentication in one Spring Boot app.
Browser -> TraceId filter -> Rate-limit filter -> Spring Security
-> Controller -> Service -> Repository -> PostgreSQL

## Data model: users
| Column | Type | Rules |
|---|---|---|
| id | uuid | primary key |
| email | varchar(254) | not null, unique, check email = lower(email) |
| password_hash | varchar(100) | not null |
| created_at | timestamptz | not null |

Later tables (plans, logs) will reference users.id.

## Decisions and trade-offs
- Server sessions, not JWT: simple logout and revocation for a server-rendered app.
  Cost: scaling to several servers needs a shared session store.
- BCrypt: built into Spring Security and deliberately slow. Argon2id is a strong
  alternative but needs an extra library and tuning.
- Flyway, not Hibernate auto-DDL: schema changes are versioned and reviewable.
  Set ddl-auto=validate.
- Unique constraint plus service check: the check gives a friendly message,
  the constraint handles races.
- In-memory rate limit (10 auth POSTs per minute per IP): no new dependency.
  Cost: resets on restart and is not shared between servers.
- Registration reveals that an email exists. Accepted for now because hiding it
  properly needs email verification.

## Functional flow
Register: submit -> CSRF and rate check -> validate DTO -> normalize email
-> check duplicate -> hash -> insert -> redirect, or re-render with error.

Login: submit -> CSRF and rate check -> load user by normalized email
-> compare BCrypt hash -> new session ID -> dashboard, or generic error.

Protected page: request -> session check -> read identity from the server-side
principal (never from a parameter) -> render.

Errors: log details with trace ID -> show generic message with the same ID.

## Tasks
1. [ ] Project setup: pom.xml using Boot 4 starters (including Flyway), .gitignore,
       .env.example (DB_URL, DB_USER, DB_PASSWORD), and
       spring.config.import=optional:file:.env[.properties]
2. [ ] Flyway V1 migration, User entity, UserRepository
3. [ ] RegistrationService: validation DTO, normalization, hashing, duplicates; unit tests
4. [ ] Security config and UserDetailsService: deny by default; permit /, /register,
       /login, /error, /css/**; keep CSRF on
5. [ ] Controllers and Thymeleaf pages
6. [ ] TraceId filter, central error handling, error page
7. [ ] Rate-limit filter with expiry of old entries; form size cap 16KB; disable multipart
8. [ ] Integration tests on a separate local database (thebetterfit_test):
       access control, CSRF, duplicate, 429, safe errors