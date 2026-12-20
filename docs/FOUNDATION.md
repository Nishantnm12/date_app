# M1 backend foundation

Implementation authorized by the user's “go ahead with the build.” This milestone implements infrastructure only, following the incremental roadmap. Product modules remain unimplemented. Billing conflicts C01/C02 and commercial payment classification remain blocked; attaching an SRS or approving a build is not legal/payment approval.

## Responsibilities and entities

Platform owns process configuration, security defaults, request correlation/logging, consistent API problems, dependency readiness, API documentation and a durable event append boundary. Its only persistent entity is `platform.outbox_events`: opaque event/aggregate identifiers, bounded type metadata, minimized JSON object payload, UTC event/creation timestamps and future delivery metadata. V1 creates the table and least-privilege grants; V2 adds the partial pending-delivery index. No customer, financial, call, consent or identity tables are claimed in M1.

`EventOutbox.append` must join an existing application transaction (`MANDATORY`) and flushes the insert there. Duplicate event IDs reject rather than overwrite. Malformed/nonobject/trailing JSON is rejected before insertion; PostgreSQL enforces object payload and required metadata. Runtime role can SELECT/INSERT only. No dispatcher, retry consumer, inbox or publishing completion exists yet; future dispatch requires a migration with carefully scoped delivery permissions.

Java namespace `com.conversationmarketplace` is provisional and makes no domain-ownership claim. Rename before public package publication if required. The 24 product package boundaries are documented but contain no product implementations.

## Implemented controls

- Java 21, Spring Boot 3.5.16, Maven wrapper 3.9.11 with distribution checksum, Spring Security/Data JPA/Data Redis, Flyway PostgreSQL, Actuator, springdoc 2.8.17; Testcontainers 1.21.4 and ArchUnit 1.4.1. Versions are explicit; recheck maintained patch/security status before production.
- Separate runtime and migration database identities. Hibernate validates only, Open Session in View off, Flyway clean/implicit baseline off. Local init creates nonsuperuser runtime/migrator roles; no production credential defaults. Local owner is only bootstrap infrastructure, never runtime.
- No generated user/password, HTTP Basic, form login or product auth bypass. Protected requests return 401 until the identity milestone supplies real auth. Test-only `@WithMockUser` is not a runtime credential or JWT implementation. Only GET liveness/readiness probes are public by default, without dependency details.
- Swagger/OpenAPI is accessible without auth only in explicit `local`, disabled by default, and refused in `prod`. Product/payment endpoints do not exist. No UI, RTC, FCM, SMS, KYC or payment adapter is pretending to be implemented.
- Problem Details include stable code and server-generated correlation ID. Validation errors omit rejected values; malformed JSON, missing route, permission failure, conflicts and dependency errors have safe bodies. Unknown JSON properties reject instead of mass-assigning unknown fields.
- JSON request logs record method, route **template**, status and duration with server correlation. They omit request URI values, query strings, authorization headers, request/response bodies and exception messages. MDC is cleared after each request. Do not turn on verbose SQL/request-body logging in deployment.
- Production environment postprocessor runs before database/bean initialization and rejects mixed dev/test profiles, public docs, schema mutation settings, Flyway clean/baseline overrides, unverified database TLS, disabled Redis TLS, or shared runtime/migration identity. This is a guard, not completed production deployment hardening.

## Local commands

Requirements: Java 21, Docker/Compose, and network access for initial Maven/image downloads. Python 3 standard library is used only to generate local credentials.

```sh
python3 scripts/init-local-env.py
./mvnw verify
docker compose --profile app up -d --build
```

The generator never overwrites `.env`, creates it mode 0600, generates unique local-only credentials and selects ports 15432 (PG), 16379 (Redis), 18080 (API). `.env` is ignored and excluded from images; `.env.example` contains no passwords. If using your own `.env`, endpoints follow its port values. Database role passwords initialize only on the first local volume creation; changing `.env` later requires deliberate database credential rotation, not deleting real data.

With generated defaults: Swagger at `http://localhost:18080/swagger-ui/index.html`; schema at `/v3/api-docs`; liveness `/actuator/health/liveness`; readiness `/actuator/health/readiness`. Protected `/api/v1/**` returns 401 because identity APIs are not built. This is an infrastructure backend, not a product demonstration.

Stop without deleting data:

```sh
docker compose --profile app down
```

Do not use `down -v` for ordinary shutdown. Local Compose is not production infrastructure; production requires managed secrets/CA trust, database and Redis operations, migration job ownership, backups/restore and reviewed provider credentials.

## This machine's Docker bridge limitation

Observed running kernel `7.3.7-arch1-1` while installed modules are `7.3.9-arch1-1`; Docker bridge startup fails with `veth ... operation not supported`. No kernel, daemon or firewall settings were changed. An explicit loopback-only host-network workaround is available; ordinary CI remains bridge-based.

```sh
TESTCONTAINERS_RYUK_DISABLED=true ./mvnw -Dmarketplace.tests.host-network=true verify
docker compose -f compose.yaml -f compose.host.yaml --profile app up -d --build
```

Test mode uses randomly selected host ports, binds both databases to 127.0.0.1, runs real PostgreSQL/Redis assertions and does not skip tests. Ryuk cannot use bridge networking here, so this opt-in mode uses explicit JVM cleanup hooks plus Testcontainers cleanup; a forcibly killed JVM still requires inspecting/removing only its labelled task containers. Normal mode keeps Ryuk. Compose host mode binds all services to loopback and requires modern Compose support for `!reset`; it is a local fallback, never a production recommendation.

A writable custom Maven cache can be selected with `-Dmaven.repo.local=/tmp/conversation-marketplace-m2` on restricted hosts. Wrapper distribution caching uses the normal Maven user directory unless `MAVEN_USER_HOME` is set explicitly; do not redirect system HOME.

## Verification gate and boundaries

`./mvnw verify` runs unit/architecture tests through Surefire and required `*IT` tests through Failsafe. Tests do not skip when Docker is missing; an unavailable dependency makes the build fail. Unit-only `test` and Docker image packaging do **not** satisfy the integration gate. Docker packages the already verified JAR rather than redownloading dependencies or rebuilding different source inside the image; run `./mvnw verify` first. CI runs complete verification before building the image and retains reports. Test-only controllers exist solely under `src/test`; they are absent from the packaged application.

Planned/run evidence is tracked in [BUILD_STATUS.md](BUILD_STATUS.md). Tests cover public event metadata bounds; module/layer dependency rules; early production rejection; Flyway V1→V2 upgrade/data preservation/drift detection/clean refusal; real runtime DB privileges; mandatory transactional outbox and rollback; real Redis TTL/concurrent SET-NX; HTTP validation/auth/authorization/probes/local-doc isolation and redacted logs. They do not establish unimplemented business rules, vendor behavior, concurrency safety of future calls/settlements or public-launch readiness.
