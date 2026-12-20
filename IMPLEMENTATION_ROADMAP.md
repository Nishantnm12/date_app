# Implementation roadmap and test gates

**Current milestone M1: foundation implemented and verified locally. M0 analysis and build approval received. Product modules remain planned.** All 72 FR IDs, 12 BR IDs and 15 AT IDs are mapped in [SRS traceability](docs/SRS_TRACEABILITY.md). Resolve affected C01–C10 rules before coding them; build approval has been received; no repeated module approval is required for routine roadmap work. No feature is marked complete without executable evidence.

## Delivery protocol for every module

Explain responsibility and boundaries → define entities/relationships → Flyway migration → domain/application logic → infrastructure repositories/adapters → thin REST endpoints/DTOs → authorization/validation → meaningful unit and real-dependency integration tests → OpenAPI/docs/trace updates → rerun affected regression suite. Do not advance to another module until the current module's gate passes. Milestones group ordered modules for planning, not permission to bypass individual gates.

| Milestone | Ordered scope | Exit evidence |
|---|---|---|
| M0 | Requirement inventory, architecture, ER, APIs, security, call/ledger design, open decisions | Brief and full SRS content reviewed; exact-ID traceability and reconciliation delivered. User authorized the build. C01–C10 decisions remain pending for affected business rules |
| M1 | Foundation/platform then module-contract skeletons only | Java 21/Maven build, pinned Boot 3.5.x, Compose PG/Redis, Flyway clean+upgrade tests, `ddl-auto=validate`, DTO/problem errors, request logging redaction, OpenAPI, Testcontainers connectivity, architecture-boundary test; no product feature claims |
| M2 | Users → administration permission core → identity | Adult/consent/account tests; OTP expiry/throttling/one-time consumption; JWT/refresh rotation+replay/logout; full role matrix, MFA step-up, IDOR and self-elevation negatives; deletion revokes sessions; real PG/Redis tests |
| M3 | Catalog/customer → verification → training → applications → listenerprofiles | Repositories/constraints and owned API tests per module; provider contracts explicit; qualification/prerequisite matrix, failed/expired verification, scenario scoring/retakes, voice quarantine, unauthorized approval, full lifecycle activation and later suspension; no external dev adapter in prod |
| M4 | Reporting/block core → safety restrictions core → presence → discovery | Bilateral block immediately excludes; unavailable result; hard-filter/ranking config separation; only approved online qualified listeners; Redis TTL expiry/flush, stale candidates, two-replica availability/reservation races and restriction races; no live money |
| M5 | Ledger → model-neutral payments port/gate; selected provider model adapter only after written classification | Balanced immutable posting/direct SQL restrictions, integer overflow/rounding, account balance locking/rebuild, reversals, duplicate events, invalid signatures, gate fail-closed tests, PG integration. No selected payment-model implementation before FR-PAY-002 written classification; no production collection/coins |
| M6 | RTC adapter → calling → earnings/settlement | Provider contract POC passes before calling; full transition matrix, concurrent accept/timeout/block/suspend, listener exclusivity after Redis loss, only two authorized media connections start time, reconnect/termination/epoch tests, crash recovery, exactly one settlement and earnings posting. Policy decisions D07/D10–D12 required for final paid-path rules |
| M7 | Refund workflows → payouts → reconciliation | Cumulative concurrent refunds, duplicate/cross-ID webhook events, payout allocation/hold races, unknown external outcome/late success, conservation, clearing/bank reconciliation. Production flows remain gated until written approval |
| M8 | Full moderation/appeals/escalation → support/disputes → referrals | Assignment scope, reason/before-after audit, warning/restriction/ban lifecycles, justified payout hold precedence, appeals, support privacy, reviewed refund handoff and referral fraud/idempotency rules |
| M9 | Notifications → analytics → remaining administration workflows | Durable outbox retries, FCM token lifecycle, WebSocket subscription isolation/resync, no message/audio-content path, aggregate accuracy and all required admin operations with MFA/permissions/audit |
| M10 | Backend hardening and production readiness | End-to-end role journeys, real PG/Redis CI, managed-vendor sandbox contract tests, capacity/soak and failure injection at approved targets, security review, restoration/deletion rehearsal, reconciliation close, all applicable MUST tests pass, API/docs complete, business/legal/store approval evidence present |

Dependencies do not require untested placeholder implementations: introduce narrow contracts first and use explicitly test-scoped fakes for unit tests only. Integration milestones use real PostgreSQL/Redis and provider sandboxes or clearly blocked evidence. If an earlier module needs a later policy outcome, keep that feature disabled and report the blocker; do not claim its gate passed. The MVP is a staged engineering plan, not a reduction of mandatory scope.

## Test strategy

Unit: JUnit 5 + Mockito where a collaboration is worth isolating; deterministic clock/IDs and property/parameterized tests for state/monetary rules. Avoid tests that merely mirror a method body. Repositories/API: Spring Boot Test with Testcontainers PostgreSQL and Redis, never H2 as the only database. Test authorization both through HTTP and application boundaries. Provider contract tests verify signatures, event semantics, idempotency and queries under sandbox credentials; sandbox success does not replace production approval.

Concurrency tests use barriers/latches and separate committed transactions/connections against real dependencies to force races; assert final database invariants, financial totals and API outcomes. Include process interruption after durable write/before callback acknowledgement, ambiguous provider timeout, Redis restart/eviction and stale lock cleanup. Repeat contention scenarios within an agreed stress budget, not only a single happy-path interleaving.

Account deletion tests cover active credentials, public discoverability, scheduled erasure, pending disputes/payouts, retained finance/audit records, direct access by prior IDs and deletion-tombstone replay after restore. Billing tests cover partial connection, reconnect jitter, timestamp precision, out-of-order callbacks, provider media vs signaling connection and conservative finalization. All report attachments/profile uploads are tested to reject conversation recordings.

## Planned commands after M1 exists

`./mvnw verify` runs unit, architecture and required Testcontainers repository/API suites; no silent integration-test skip. A separately named sandbox profile runs vendor contracts with configured test credentials. CI publishes test reports, migration validation, dependency/security scan results and image build metadata; a skipped container/vendor suite is visibly missing evidence, never a green completion claim. Pin toolchains and image versions; no production credentials in CI logs.

## Completion definition

All mandatory requirements have implementing code, migration/API contract if applicable, passing named tests and reviewed evidence. Critical call/financial concurrency and failure scenarios pass on real dependencies. External integrations are production-configured and not masquerading development adapters. Documentation reflects actual behavior; all launch-blocking decisions/approvals are resolved. Frontends remain separately scoped and unstarted until explicitly authorized.

## SRS amendments to milestone scope

M2 includes pre-account adult gate, account-state events, in-app and public web deletion-request contracts (public page delivery remains separately authorized). M3 includes fixed style vocabulary, avatar selection without customer media upload, complete safe listener DTO and pre-call quote disclosure. M6 adds authoritative remaining-budget view and mandatory no-negative/stop control, plus zero/failed-call policy once C01 resolves. M7 includes payout destination verification, earnings lifecycle projections and published versioned payout terms before listener acceptance. M8 includes metadata-based fraud rules, mandatory one-level capped listener referrals with verification/activity gate (manual review permitted, unsafe automatic awards prohibited), evidence view audit, case SLA and tracked grievances. M9 includes all §14 metrics/attribution and localized critical-content contracts.

M10 preserves the SRS's proposed numeric targets and ≥100-concurrent-call managed-RTC trial; document the path/cost to 1,000 calls. The 100-call trial requires 200 media participants and provider quotas. Agree pilot workload before assessing API p95 <500 ms; target setup p95 ≤15 seconds, availability 99.5%, crash-free app sessions ≥99% and failed attempts <5% with documented exclusions. Device/client-only evidence remains pending until frontend work is authorized. No backend-only completion report may assert full public-launch completion. Public launch also requires published/versioned policies and staffed KYC/training/safety/fraud/reconciliation/support operations under §18.

SHOULD entries retain their priorities. Favourite/rebook/scheduling, user-defined daily/weekly limits and improved statement/connection UI may phase as the SRS permits; mandatory disclosed per-call budget enforcement, listener referral eligibility/caps and server financial correctness may not.

## Implementation evidence

The foundation implementation and setup are in [FOUNDATION.md](docs/FOUNDATION.md); test/image/runtime evidence and remaining gates are in [BUILD_STATUS.md](docs/BUILD_STATUS.md). Only foundation infrastructure has been implemented so far. Upcoming users → permission core → identity work must pass its own migrations, authorization and real-dependency tests; no SRS business requirement is marked complete from a package skeleton.
