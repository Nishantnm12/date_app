# Backend architecture proposal

Implementation status: M1 foundation only. [Foundation details](docs/FOUNDATION.md) and [verification evidence](docs/BUILD_STATUS.md) distinguish running infrastructure from the planned product design below.

## Deployment and data flow

A modular monolith: one Java application artifact with private module internals and explicit public application contracts. Multiple identical replicas can serve API requests; scheduled jobs use durable database claims. No service mesh, Kafka or custom RTC infrastructure is required initially.

```mermaid
flowchart LR
  Mobile[Future Flutter customer/listener app] --> Edge[TLS ingress / request limits]
  Admin[Future responsive admin console] --> Edge
  Edge --> App[Spring Boot modular monolith]
  App --> PG[(PostgreSQL authoritative state)]
  App --> Redis[(Redis ephemeral coordination)]
  App --> Object[Private voice introduction storage]
  App --> RTC[Managed RTC control API]
  Mobile <-->|Audio media only| RTC
  RTC -->|Authenticated webhook| App
  App --> Providers[SMS / KYC / FCM / gated payments]
  Providers -->|Authenticated callbacks| App
  App --> Obs[Redacted logs / metrics / traces]
  PG --> Jobs[Inbox / outbox / durable job tables]
  Jobs --> App
```

Media bypasses our backend; no conversation audio enters application storage. Public object URLs are not permanent: approved introductions use short-lived read access. KYC uses provider references, not application-stored identity documents.

## Module catalog

A module owns its tables, repositories and invariants. Other modules use its contracts and immutable DTOs/identifiers, never its JPA entities or repositories. Explicit foreign keys are still used across owned tables for integrity. Dedicated discovery/analytics projections are rebuilt through published events; constrained read contracts can provide fresh eligibility. Cross-module atomic application workflows can share the local PostgreSQL transaction through contracts; no independent nested commit for critical invariants.

| # | Module/package | Owns / responsibility | Public dependencies |
|---|---|---|---|
| 1 | identity | OTP, access/refresh sessions, MFA, device sessions | users, administration permission evaluation |
| 2 | users | account state, adult eligibility, consent, deletion | audit; notification requests via events |
| 3 | customer | profiles, preferences, repeat-listener preferences | users, catalog |
| 4 | applications | listener lifecycle and completion gate | users, verification, training, listenerprofiles |
| 5 | verification | KYC provider references and attested age/identity | users |
| 6 | training | content versions, completion, scenario results | users |
| 7 | listenerprofiles | approved discoverable profile, qualifications, rates | catalog, users |
| 8 | discovery | hard eligibility filters, ranking, match attempts | customer, listenerprofiles, presence, reporting, users |
| 9 | presence | online TTL, availability slots, durable eligibility version | listenerprofiles, users |
| 10 | calling | session aggregate, participants, exclusivity, deadlines, billable intervals | discovery, presence, users, reporting, rtc, payments funding port |
| 11 | rtc | provider rooms, token grants, verified event normalization | no domain ownership outside RTC |
| 12 | payments | replaceable funding/collection/refund adapter, compliance gate | ledger |
| 13 | ledger | accounts, immutable journals, balance and allocation locks | no business modules |
| 14 | earnings | settlement orchestration, charge allocation, earnings projection | calling read/event contract, ledger |
| 15 | payouts | eligibility, holds, approval, transfer/reconciliation | earnings, ledger, payment transfer port, safety |
| 16 | referrals | attribution, eligibility, incentive review | users, safety, ledger when approved |
| 17 | safety | effective restriction policy, safety escalation | users for lifecycle application |
| 18 | reporting | bilateral blocks, reports, immutable report history | users; own participation projection fed by calling events |
| 19 | moderation | cases, assignment, decisions, appeals | reporting, safety, applications |
| 20 | support | tickets, disputes, refund-review workflow | calling read contract, payments, moderation |
| 21 | administration | RBAC grants, permission evaluation, privileged workflows | module public admin contracts |
| 22 | audit | append-only privileged and lifecycle evidence | none |
| 23 | notifications | inbox notices, device registration, FCM dispatch | recipient lookup via users contract |
| 24 | analytics | metadata aggregates and finance-safe reporting | published events / approved read contracts |

`catalog` owns shared reference vocabulary (language, dialect, intent, tag, style); `platform` owns transport/runtime infrastructure, inbox/outbox and request context. These are supporting packages, not unrequested product services. `policy` contracts for eligibility/authorization are narrow interfaces implemented in owning modules. Reporting authorization uses its own participation projection fed by session events, avoiding a calling↔reporting contract cycle; a delayed projection may defer a report for verification but cannot grant unauthorized access. Event consumers avoid circular synchronous dependencies: identity asks users for status, users never calls identity; account-state events cause identity revocation. Listener approval is coordinated by applications; listenerprofiles does not call applications back. Calling publishes completed facts; earnings settles and calls a narrow settlement acknowledgement command, without calling holding an earnings dependency.

## Module dependency and event diagram

Solid arrows mean use of a public contract; dashed arrows mean asynchronous facts. This shows principal flows; the catalog table specifies remaining dependencies.

```mermaid
flowchart TD
  Identity --> Users
  Customer --> Users
  Applications --> Verification
  Applications --> Training
  Applications --> ListenerProfiles
  ListenerProfiles --> Catalog
  Presence --> ListenerProfiles
  Discovery --> Presence
  Discovery --> Customer
  Discovery --> ListenerProfiles
  Discovery --> Reporting
  Calling --> Discovery
  Calling --> Reporting
  Calling --> RTC
  Calling --> FundingPort[Payments funding contract]
  Calling -. SessionEnded .-> Earnings
  Earnings --> Ledger
  Earnings -. SettlementPosted .-> Calling
  Payments --> Ledger
  Payouts --> Ledger
  Payouts --> Safety
  Referrals --> Safety
  Moderation --> Reporting
  Moderation --> Safety
  Moderation --> Applications
  Support --> Payments
  Administration --> Moderation
  Administration --> Payouts
  Users -. AccountRestricted .-> Identity
  Users -. AccountRestricted .-> Calling
  Changes[Committed module changes] -.-> Audit
  Changes -.-> Notifications
  Changes -.-> Analytics
```

Security interception and synchronous audit appends are cross-cutting infrastructure, not unbounded mutual dependencies. ArchUnit/module tests must prevent cycles in production contract dependencies and repository/entity leakage.

## Transaction, concurrency and failure model

- PostgreSQL row locks/unique constraints decide call ownership and financial correctness. Redis locks reduce contention but cannot confer ownership. Revalidate eligibility after acquiring durable participant/eligibility locks.
- Use consistent user-ID lock ordering across matching, acceptance, block, suspension and deletion. All commands recheck effective restrictions. A racing block either commits first and prevents reservation, or commits afterward and prevents every later match; current-call termination is a separately approved policy.
- Commit aggregate changes, business events and outbox records together. Inbox uniqueness scopes provider+event ID, plus provider-specific semantic deduplication. Database-backed job deadlines survive restarts.
- External side effects occur after commit with idempotent keys and retry/reconciliation. Never hold a database transaction open while calling a vendor. Ambiguous timeout means reconcile, not blindly create a second charge/transfer.
- Consumers use retry backoff, bounded attempts and an operator-visible dead-letter status. At-least-once delivery with idempotent effects; no claim of network-wide exactly-once delivery.
- POST idempotency records bind principal, operation, key and request digest. Same key/different payload returns conflict. Durable financial uniqueness survives any HTTP cache retention policy.
- Redis loss invalidates presence and stops new matching until refreshed. Postgres remains authoritative for reservations. Database outage stops new mutations, billing finalization and tokens; a recovery process bounds/ends uncertain calls using approved policy.

## Maven and package layout

Proposed single Maven module initially; package visibility and architecture tests enforce domain boundaries without creating 24 build modules. A split remains possible if build isolation later merits it.

```text
pom.xml                         # Boot 3.5.x BOM; Java 21; Maven wrapper later
src/main/java/in/<owned-domain>/conversation/
  MarketplaceApplication.java
  identity/                     # repeat this layout per domain module
    api/                        # controllers, validated DTOs, response mapping
    application/                # transactional use cases, outbound ports
    domain/                     # aggregates, value types, domain rules/events
    infrastructure/             # JPA mappings/repos, provider/security adapters
    contracts/                  # stable public commands, views, facts
  users/ customer/ applications/ verification/ training/
  listenerprofiles/ discovery/ presence/ calling/ rtc/
  payments/ ledger/ earnings/ payouts/ referrals/
  safety/ reporting/ moderation/ support/ administration/
  audit/ notifications/ analytics/ catalog/
  platform/                     # web errors, outbox/inbox, clocks, observability
src/main/resources/
  application.yml               # environment references, no credentials
  db/migration/                 # globally ordered Flyway migrations
src/test/java/...               # unit, repository, API, architecture tests
src/test/resources/              # nonproduction fixtures
compose.yaml                    # foundation milestone only
Dockerfile                      # nonroot, pinned runtime, health checks
```

The reverse DNS namespace is pending domain ownership. Domain policies have no controller/provider dependencies. JPA mappings may live separately when framework coupling would obscure invariants; avoid automatic mapper/repository abstraction layers without a need.

## Operational architecture

Compose supplies local PostgreSQL, Redis and optional explicitly labelled development providers; it is not a production HA topology. Production needs managed/operated database PITR, restore drills, encrypted transport/storage, dedicated roles, managed Redis, private object storage, secret manager/KMS, TLS ingress, restricted provider webhooks and FCM egress. Flyway runs as a controlled deploy job with a separate DDL role; application uses `ddl-auto=validate`. Use expand/contract migrations across rolling releases and backups before destructive changes.

Expose authenticated/restricted health, readiness, redacted structured logs and metrics for OTP abuse, reservation conflicts, stuck sessions, webhook lag, missing evidence, ledger imbalance (must be zero), reconciliation differences and outbox backlog. Avoid phone/user IDs as unbounded metric labels. Define on-call ownership, region, autoscaling and SLO/RPO/RTO in the decision register before launch. Durable watchdogs end abandoned sessions and detect ledger/provider discrepancies. FCM/WebSocket delivery never establishes call acceptance, payment success or billing truth.

## SRS v1.0 reconciled responsibilities

The full SRS adds explicit responsibilities within the existing modules rather than new services. Users owns verified public web deletion requests and lifecycle event history; catalog/customer owns pseudonyms/avatar selection and the four specified styles; listenerprofiles/calling owns immutable quote/rate disclosure; calling/payments owns budget fences and mandatory stop/no-negative customer balance. Payouts owns verified beneficiary references, payout terms/version acknowledgements and eligibility; earnings owns event-backed pending/available/requested/paid/held/reversed projections. Referrals/safety owns capped one-level verified-milestone awards and metadata-based fraud detection/review. Moderation owns SLA/due time and access-audited evidence, support owns public grievance route and complaint status, analytics owns all §14 metrics/cohort/source definitions.

Payouts publishes immutable terms versions; calling uses a local event-fed terms-acknowledgement read projection before listener acceptance. Calling does not acquire a broad dependency on payout transfer workflows. Fraud review does not mutate call/identity evidence. Additional schema and contract proposals appear in [DATABASE.md](DATABASE.md), [API.md](API.md), and [SRS_SUPPLEMENT.md](docs/SRS_SUPPLEMENT.md). C01–C10 in reconciliation are pending architecture/business decisions, not implemented exceptions.

SRS §10 proposed targets are retained: 99.5% monthly availability, normal API p95 <500 ms, setup p95 ≤15 seconds, ≥99% crash-free client sessions, <5% failed attempts with documented exclusions, ≥100 simultaneous 1:1 call load trial and a 1,000-call cost/capacity plan. Provider/client targets need real media/device testing, not only backend HTTP load. Region, pilot request mix, RPO/RTO, retention and staffing remain unresolved.
