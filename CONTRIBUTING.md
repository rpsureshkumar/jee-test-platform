# Contributing

## Layout
```
backend/            Spring Boot service (Maven)
  src/main/java/in/jeeplatform/backend/<feature>/   controller, service, repository, DTO records
  src/main/java/in/jeeplatform/backend/error/       shared error handling
  src/main/resources/db/migration/                  Flyway migrations (V<n>__<what>.sql)
  src/test/java/                                    tests, mirroring the main packages
question-bank/      question content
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
| Tests | JUnit 5, MockMvc, Testcontainers (`postgres:16-alpine`) |

## Commands (run from the repository root)
- Build and test: `mvn -f backend/pom.xml verify`
- Run: `mvn -f backend/pom.xml spring-boot:run`
- Docker must be running for tests; Testcontainers starts PostgreSQL itself.

Configuration comes from environment variables: `DATABASE_URL` (default `jdbc:postgresql://localhost:5432/jee`),
`DATABASE_USERNAME`, `DATABASE_PASSWORD`. Never commit secrets.

## Code rules
- Layers: `controller` -> `service` -> `repository`. Controllers hold no business logic.
- Request and response DTOs are Java records; validate input with Jakarta Validation.
- Classes are nouns, methods are verbs, variables are full words; methods stay under about 30 lines.
- Comments explain why, not what.
- Database changes only through new Flyway migrations; never edit one that has been merged.

## Error format
Every error response is JSON, with no stack trace or exception text:
```json
{"code": "NOT_FOUND", "message": "Not found"}
```
Codes in use: `NOT_FOUND` (404), `METHOD_NOT_ALLOWED` (405), `VALIDATION_ERROR` (400, message lists the
fields), `BAD_REQUEST` (400), `INTERNAL_ERROR` (500). Add new codes in `GlobalExceptionHandler`.

## Tests
- Every public service method has a unit test; every endpoint has a MockMvc test covering its acceptance criteria.
- Integration tests import `PostgresTestConfiguration` to get a real PostgreSQL 16 container. No H2.
- Test names state behaviour, e.g. `unknownPathReturnsNotFoundInStandardErrorFormat`.

## Commits
One subject line: the ticket key, then the change in the imperative, under 72 characters, no full stop.
Example: `JEE-3 Add health endpoint`. Work on the ticket's own branch.
