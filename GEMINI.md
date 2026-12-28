# theBetterFit
AI workout planner: log sets, progress training, adapt to missed, shortened or blocked sessions.
Backend and AI logic matter most; keep the UI minimal and usable on a phone.

## Stack
Java 21, Spring Boot 4.x, Maven wrapper, Spring MVC, Thymeleaf, Bootstrap,
Spring Security, Spring Data JPA, PostgreSQL, Flyway, JUnit.

## Commands (Windows: use mvnw.cmd)
- Build: `./mvnw clean package`
- Run: `./mvnw spring-boot:run`
- Test: `./mvnw test`

## Working rules
- Implement ONLY the requested task from `docs/<feature>/design.md`; never skip ahead.
- Read that feature's `spec.md` first. Ask if spec and design conflict.
- Work on `feature/<name>`. Explain changes and reasons in plain English.
- Layers: controller -> service -> repository. Business rules live in services.

## Security (OWASP 2025)
- A01: authorize server-side on every protected route and query; scope data by the logged-in user.
  Allow-list and validate any external URL the server fetches.
- A02/A04: no hardcoded secrets; read from server-side `.env` (gitignored); keep `.env.example`.
  Never expose secrets to the browser.
- A03: no new dependency without approval; prefer built-ins; verify names in official registries.
- A05: validate all input server-side; parameterized queries/JPA only; use `th:text`,
  never `th:utext` or raw `innerHTML` with user data.
- A02/A10: central error handling; generic message plus trace ID; no stack traces or DB errors.
- Abuse: rate-limit public/auth endpoints; cap request sizes.
- Agentic safety: no production credentials; no destructive commands without manual approval.