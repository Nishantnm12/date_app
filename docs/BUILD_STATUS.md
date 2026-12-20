# Build status — M1 foundation

**M1 foundation is implemented and verified locally.** The user authorized the build after SRS reconciliation. Product modules remain planned; this is not a completed marketplace or production launch. No additional approval is requested for ordinary subsequent roadmap work. C01/C02 and written payment classification still gate affected business behavior.

## Executed evidence

Final clean verification used Java 21.0.13.1, pinned Maven wrapper 3.9.11, Spring Boot 3.5.16, PostgreSQL 17.7 and Redis 7.4.7. **50 tests passed: 24 unit/architecture and 26 integration; zero failures, errors or skipped tests.** See the minimized [test receipt](evidence/foundation-tests.json), including suite counts and JAR checksum. Full local reports are in `target/surefire-reports` and `target/failsafe-reports`.

```sh
TESTCONTAINERS_RYUK_DISABLED=true MAVEN_USER_HOME=/tmp/conversation-marketplace-maven-user ./mvnw -B -ntp -Dmaven.repo.local=/tmp/conversation-marketplace-m2 -Dmarketplace.tests.host-network=true clean verify
```

The explicit local networking mode is necessary because the machine's Docker bridge fails to create veth interfaces. Real PostgreSQL/Redis containers ran; no tests were skipped or replaced with mocks/H2. Ordinary bridge-mode CI is configured but has not been executed here. JVM cleanup removed test containers after the successful run.

| Evidence | Suite / actual assertions | Requirement contribution |
|---|---|---|
| 6 unit tests | `OutboxEventTest`: required/bounded metadata and identity/time | Validated foundation event contract only |
| 14 unit tests | `ProductionConfigurationGuardTest`: valid config, unsafe overrides, mixed profiles, verified TLS, duplicate/false TLS flags, early rejection before DB init | Brief §13 secrets/schema/least-privilege foundation; not full production security certification |
| 4 architecture tests | `ArchitectureTest`: no module cycles, API/persistence separation, contract-only cross-module access; domain rule permits empty domain packages until product implementation | Brief §2 boundaries/inversion; skeletons are not product modules |
| 11 HTTP tests | `HttpContractIT`: safe 401/403/404, current-state test permissions, validation/malformed/unknown JSON, no secret echo/logging, template-only route logs/MDC cleanup, public probes, private docs by default | Brief §12/13 foundation HTTP behavior only; no JWT/user roles implemented |
| 2 local-doc tests | `LocalDocumentationIT`: explicit local Swagger/OpenAPI, protected product routes remain protected | OpenAPI and local-profile isolation |
| 2 Redis tests | `RedisIntegrationIT`: actual TTL expiry and eight simultaneous SET-NX contenders yield one winner | Brief §4 ephemeral workloads/test harness; no claim of future call ownership correctness from Redis |
| 1 migration test | `FlywayMigrationIT`: V1 install, event preserved during V2 upgrade, pending index exists, repeat migrate is no-op, clean denied, checksum drift detected | Brief §4 Flyway-only/schema upgrade foundation |
| 10 persistence tests | `OutboxPersistenceIT`: real JSONB/UTC roundtrip, transactional rollback, caller transaction mandatory, duplicate cannot overwrite, invalid JSON leaves no row, runtime cannot update/delete/create tables | Brief §2/13 transactional and least-privilege foundation |

## Container/runtime check

Runtime image packages the **same verified JAR**, runs as UID/GID 10001, and pins the Java runtime image by digest. It does not rebuild different code or silently skip an integration gate. Compose applies read-only app filesystem, writable temporary filesystem, dropped capabilities, no-new-privileges, separate DB credentials and Redis authentication. Local credentials are generated into ignored mode-0600 `.env`, not committed or copied into images.

Local host-mode Compose was built and started; PostgreSQL, Redis and application all reported healthy. [Runtime receipt](evidence/foundation-runtime.json): readiness 200 with only `{status: UP}`, OpenAPI 200, Swagger 200, protected `/api/v1/me` 401 with safe Problem Details. Packaged JAR was inspected to confirm test controllers/fixtures are absent. The stack remains running on loopback with generated API port 18080.

[Run/stop instructions and networking limitations](FOUNDATION.md) describe standard Compose and the explicit host override. No production deployment, kernel/firewall change, remote publication or user-data deletion was performed. The local database volume is retained. Compose startup only tested the local profile; TLS/production infrastructure remains future operational work.

## Completed scope and remaining work

Completed: Maven/toolchain/wrapper, 24 documented package boundaries, dependency configuration, Flyway V1/V2, runtime/migrator role separation, JPA schema validation, Redis connectivity, safe API errors, request correlation/redaction, security defaults/method-security wiring, early production guards, local OpenAPI, transactional outbox append, Docker/local Compose and CI workflow definition.

Not implemented: users/adult-consent lifecycle, OTP/JWT/refresh/MFA product flows, actual RBAC, listener onboarding, discovery/presence business rules, calling/RTC, payments, ledger/earnings/payouts/referrals, moderation/support/notifications/analytics, WebSocket/FCM/provider adapters, outbox dispatch/inbox/jobs, public web deletion page, mobile/admin frontends or the managed 100-call trial. Those remain governed by the original brief and exact-ID SRS register. Dependency update configuration is present; CI, vulnerability scan results and production migration-job separation are not claimed as executed evidence.

Next milestone: users/adult/consent/deletion core, administration permission core, then identity, each with its own migrations, authorization/validation and real-dependency test gate. Billing conflict resolution can proceed independently; no payment flow is implemented while classification is outstanding.
