# Spec 01: Accounts

## Problem
Plans and training logs are personal. The app must know who is asking
so that each user sees only their own data.

## Functional requirements
- Register with email and password.
- Log in and log out.
- View a protected dashboard showing your own email.

## Contracts
| Request | Input | Result |
|---|---|---|
| GET /, /register, /login | none | 200 |
| POST /register | email, password, CSRF token | 302 /login?registered; 400 invalid; 409 duplicate |
| POST /login | username (email), password, CSRF token | 302 /dashboard; failure 302 /login?error |
| POST /logout | CSRF token | 302 /login?logout |
| GET /dashboard | session | 200; anonymous 302 /login |

Any rate-limited POST returns 429. A missing or bad CSRF token returns 403.

## Constraints
- Email: valid format, max 254 characters, trimmed and lowercased.
- Password: at least 15 characters, at most 72 UTF-8 bytes (BCrypt's limit).
- Minimal Bootstrap pages. No password reset, email verification or social login.

## Edge cases and errors
- Same email in different case is a duplicate.
- Two simultaneous registrations: only one succeeds.
- Wrong email and wrong password show the same message.
- Database failure shows a generic error with a trace ID.

## Acceptance criteria
- [ ] Register, log in and log out work.
- [ ] Only a BCrypt hash is stored.
- [ ] Anonymous users cannot reach /dashboard.
- [ ] Duplicate, invalid and rate-limited requests behave as above.
- [ ] No secrets in Git; no internal details in error pages.
- [ ] All tests pass.