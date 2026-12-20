# Conversation Marketplace — architecture review

Status: **M1 backend foundation implemented and verified locally.** The user authorized the build. Product modules, authentication, RTC, payments and frontends remain unimplemented. See [foundation setup](docs/FOUNDATION.md) and [build evidence](docs/BUILD_STATUS.md).

## Specification baseline

Both the original project brief and the subsequently supplied **Conversation Marketplace SRS v1.0**, dated 12 December 2026, have now been read in full. The SRS is the primary functional baseline; the user brief retains explicit workflow, technology and security constraints. The subsequent “go ahead with the build” authorized implementation. See [reconciliation and unresolved conflicts](docs/SRS_RECONCILIATION.md), [72-ID SRS traceability](docs/SRS_TRACEABILITY.md), and [additional design details](docs/SRS_SUPPLEMENT.md). Product features and their tests remain planned; foundation evidence is tracked separately.

## Review package

| Requested deliverable | Document |
|---|---|
| Product and requirement analysis | [PRODUCT_ANALYSIS.md](docs/PRODUCT_ANALYSIS.md) |
| Complete backend architecture; module dependencies; Maven structure | [ARCHITECTURE.md](ARCHITECTURE.md) |
| Database ER diagrams and relationships | [DATABASE.md](DATABASE.md) |
| API inventory | [API.md](API.md) |
| Security and authorization | [SECURITY.md](SECURITY.md) |
| Call lifecycle and billing | [CALLING_AND_BILLING.md](docs/CALLING_AND_BILLING.md) |
| Double-entry ledger | [FINANCIAL_LEDGER.md](docs/FINANCIAL_LEDGER.md) |
| Milestones and acceptance tests | [IMPLEMENTATION_ROADMAP.md](IMPLEMENTATION_ROADMAP.md) |
| MUST/mandatory requirement mapping | [REQUIREMENT_TRACEABILITY.md](REQUIREMENT_TRACEABILITY.md) |
| Business, vendor, compliance decisions | [OPEN_DECISIONS.md](docs/OPEN_DECISIONS.md) |
| Proposed architecture decisions | [ADRs](docs/adrs/README.md) |
| External source evidence and limits | [REFERENCES.md](docs/REFERENCES.md) |

## Approval boundary

Build approval has been received. Work follows the incremental roadmap: complete each module and its required tests before moving to the next. The foundation does not resolve the documented failed-call/lifecycle policy conflicts. Written payment classification/legal approval remains a separate gate before implementing a selected commercial payment model.

## Intended stack

Java 21, Spring Boot 3.5.x, Maven, Spring Security, Spring Data JPA/Hibernate, PostgreSQL, Flyway, Redis, WebSocket, OpenAPI, FCM, Docker/Compose; JUnit 5, Mockito, Spring Boot Test and Testcontainers. Java 21 fits the documented Spring Boot 3.5 system requirements. Pin a supported patched 3.5.x version at foundation time and record its maintenance plan; do not silently switch major versions.

## Build and run locally

```sh
python3 scripts/init-local-env.py
./mvnw verify
docker compose --profile app up -d --build
```

With generated local settings, Swagger is at `http://localhost:18080/swagger-ui/index.html`; readiness is `/actuator/health/readiness`. No product login/API exists yet. `.env` is private, ignored and never overwritten by the generator.

This machine currently lacks Docker bridge/veth support. Use the explicit local workaround here:

```sh
TESTCONTAINERS_RYUK_DISABLED=true ./mvnw -Dmarketplace.tests.host-network=true verify
docker compose -f compose.yaml -f compose.host.yaml --profile app up -d --build
```

This runs real dependencies; tests are not skipped. See [foundation details](docs/FOUNDATION.md) for cleanup, ports, environment variables, database roles, security boundaries and production limitations. Stop with the same Compose files plus `--profile app down`; do not delete volumes for routine shutdown.
