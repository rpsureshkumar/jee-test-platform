# Contributing

## Layout
```
backend/            Spring Boot service (Maven)
  src/main/java/in/jeeplatform/backend/<feature>/   controller, service, repository, DTO records
  src/main/java/in/jeeplatform/backend/error/       shared error handling
  src/main/resources/db/migration/                  Flyway migrations (V<n>__<what>.sql)
  src/test/java/                                    tests, mirroring the main packages
frontend/           web app (React, TypeScript strict, Vite); source in src/, browser tests in e2e/
question-bank/      question content and source papers
```
Each deployable part gets its own top-level folder. Nothing else at the root except README, CONTRIBUTING,
docker-compose, CI configuration and .gitignore.

## Versions
| Part | Version |
|---|---|
| Java | 21 |
| Spring Boot | 4.2.1 |
| Build | Maven 3.9+ |
| Database | PostgreSQL 16 |
| Migrations | Flyway |
| Backend tests | JUnit 5, MockMvc, Testcontainers (`postgres:16-alpine`) |
| Node | 22 LTS |
| Frontend tests | Vitest, Testing Library, Playwright |

## Backend commands (run from the repository root)
- Build and test: `mvn -f backend/pom.xml verify`
- Run: `mvn -f backend/pom.xml spring-boot:run`
- Docker must be running for tests; Testcontainers starts PostgreSQL itself.

Configuration comes from environment variables: `DATABASE_URL` (default `jdbc:postgresql://localhost:5432/jee`),
`DATABASE_USERNAME`, `DATABASE_PASSWORD`. Never commit secrets.
The first admin account is created at start-up when no admin exists and `ADMIN_EMAIL` and `ADMIN_PASSWORD` are set
(`ADMIN_DISPLAY_NAME` is optional).
`CONSENT_LINK_BASE_URL` is the public page a parent's consent link points to (the token is appended).
Consent emails go over SMTP when `MAIL_HOST` is set (`MAIL_PORT`, `MAIL_USERNAME` and `MAIL_PASSWORD` as the server needs);
`CONSENT_MAIL_FROM` is the sender address. With no `MAIL_HOST` nothing is sent and resending reports `EMAIL_FAILED`.

## Frontend commands (run from the repository root)
- `npm --prefix frontend ci` install
- `npm --prefix frontend run dev` dev server, `/api` proxied to `localhost:8080`
- `npm --prefix frontend test` unit and component tests (Vitest, Testing Library)
- `npm --prefix frontend run build` type check and production build
- `npm --prefix frontend run test:e2e` Playwright; builds and serves the app itself.
  First run on a machine: `npm --prefix frontend exec playwright install chromium`
- `npm --prefix frontend run test:journeys` end-to-end journeys against the real backend (sign in, change
  password, student management, access checks). Needs Docker and the backend jar
  (`mvn -f backend/pom.xml package -DskipTests`); it starts PostgreSQL (`postgres:16-alpine`), the jar and the
  built frontend itself, and fails if Docker is missing. The journeys run one at a time on `localhost`
  (the session cookie is Secure, which Chromium accepts over http only on `localhost`). They run in CI from
  `.github/workflows/journeys.yml`. The journeys start the backend with the `test-clock` profile, which swaps the
  clock for one a journey can move (`POST /api/admin/test-clock`, admin only) and runs the auto-submit job every
  second; never set that profile anywhere else. `npm --prefix frontend run typecheck:e2e` type-checks the e2e files.
- `npm --prefix frontend run test:e2e:consent` consent journeys in the browser against the real backend; needs Docker
  (starts PostgreSQL and a GreenMail test mail server, then the backend) and port 8080 free.

## Backend code rules
- Layers: `controller` -> `service` -> `repository`. Controllers hold no business logic.
- Request and response DTOs are Java records; validate input with Jakarta Validation.
- Classes are nouns, methods are verbs, variables are full words; methods stay under about 30 lines.
- Comments explain why, not what.
- Database changes only through new Flyway migrations; never edit one that has been merged.

## Frontend code rules
- React function components; one component per file, named like the file.
- All API calls go through `src/api/client.ts`, base path `/api`.
- No third-party scripts, fonts, styles or analytics. The Content-Security-Policy allows `self` only
  (set in `index.html` and in `vite.config.ts` headers). Maths uses KaTeX bundled from npm.

## Error format
Every error response is JSON, with no stack trace or exception text:
```json
{"code": "NOT_FOUND", "message": "Not found"}
```
Codes in use: `NOT_FOUND` (404), `METHOD_NOT_ALLOWED` (405), `VALIDATION_ERROR` (400, message lists the
fields), `BAD_REQUEST` (400), `INVALID_CREDENTIALS` and `UNAUTHENTICATED` (401), `FORBIDDEN` (403),
`SIGN_IN_LOCKED` (429), `CONFLICT` (409), `GONE` (410, expired or used consent link), `EMAIL_FAILED` (502),
`INTERNAL_ERROR` (500). Add new codes in `GlobalExceptionHandler`.

## Tests
- Every public service method has a unit test; every endpoint has a MockMvc test covering its acceptance criteria.
- Integration tests import `PostgresTestConfiguration` to get a real PostgreSQL 16 container. No H2.
- Test names state behaviour, e.g. `unknownPathReturnsNotFoundInStandardErrorFormat`.

## Commits
One subject line: the ticket key, then the change in the imperative, under 72 characters, no full stop.
Example: `JEE-3 Add health endpoint`. Work on the ticket's own branch.
