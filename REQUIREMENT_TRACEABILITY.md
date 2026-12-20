# Requirement traceability — supplied brief baseline

**Product obligations remain PLANNED. M1 provides partial foundation evidence only; see [BUILD_STATUS.md](docs/BUILD_STATUS.md). No complete product obligation is marked PASS.** Test names below are proposed acceptance identifiers, not existing test classes or passing results. Module-level rows are refined into executable assertions during implementation. Operational/policy prohibitions require review evidence as well as automated tests; no automated test claims to inspect unrecorded speech.

Source: [full supplied brief](docs/requirements/SUPPLIED_PROJECT_BRIEF.md), sections as cited. The separate SRS has now been read and reconciled. These 148 rows retain user-brief constraints; the exact 72 functional IDs, 12 business rules, 15 acceptance cases and non-functional/release mappings are in [SRS_TRACEABILITY.md](docs/SRS_TRACEABILITY.md). A source requirement may map to multiple rows; compound rows enumerate related assertions and do not exempt individual clauses.

| ID | Brief § | Mandatory obligation | Owner | Milestone | Planned test / review evidence |
|---|---|---|---|---|---|
| R001 | 1 | Adults only; no underage capabilities | safety/users | M2/M8 | AdultGateIT: reject underage/unknown eligibility before protected operations |
| R002 | 1 | Respectful non-sexual conversations; no dating/escorting | safety/users | M2/M8 | CommunityPolicyReview + ModerationIT: required policy acceptance, training, violation enforcement |
| R003 | 1 | No direct messaging or external contact exchange | safety/users | M2/M8 | ForbiddenSurfaceIT: no peer messaging endpoint/data grants; ProfileModerationIT rejects contact fields; listener playbook review |
| R004 | 1 | No public/group rooms; private one-to-one audio only | safety/users | M2/M8 | RtcAuthorizationContractIT: exactly assigned pair, no video/data/third-party grants |
| R005 | 1 | No call recording/transcription/replay | safety/users | M2/M8 | NoRecordingContractIT: project/room/token controls; UploadPolicyIT rejects conversation audio; retention inspection |
| R006 | 1 | No clinical counselling/medical advice/emergency claims | safety/users | M2/M8 | PolicyContentReview: customer copy, listener training and escalation scripts |
| R007 | 1 | India, Hindi/Hinglish; customer/listener/admin surfaces | safety/users | M2/M8 | CatalogIT + RoleJourneyIT: approved launch vocabulary and role-specific contracts; frontends deferred |
| R008 | 2 | Java 21, Spring Boot 3.5.x and Maven | platform | M1 | ToolchainCI: pinned Java/BOM/compiler and Maven build |
| R009 | 2 | Spring Security, JWT with refresh rotation | platform | M1 | AuthIT: configured filter chain, JWT rejection and atomic refresh rotation |
| R010 | 2 | JPA/Hibernate, PostgreSQL and Flyway | platform | M1 | MigrationRepositoryIT: real PG mappings, clean/upgrade Flyway, ddl-auto validate |
| R011 | 2 | Redis and WebSocket realtime events | platform | M1 | RedisIT + RealtimeIT: real TTL/coordination and authenticated event delivery |
| R012 | 2 | OpenAPI/Swagger, FCM and Docker/Compose | platform | M1 | ApiContractCI + FcmContractIT + ContainerSmokeIT: schemas, push adapter and isolated dependency services |
| R013 | 2 | JUnit 5, Mockito, Boot Test, Testcontainers PG and Redis | platform | M1 | TestHarnessCI: real-dependency suites required, mocking limited to isolated collaboration tests |
| R014 | 2 | Modular monolith; domain/application/infrastructure/API; inversion and SOLID | platform | M1 | ArchitectureTest + design review: contract-only dependencies, thin API, no cycles/provider leakage |
| R015 | 2 | Transactional consistency; explicit boundaries; no premature microservices | platform | M1 | TransactionFailureIT: atomic aggregate/outbox/ledger; deployment review verifies single artifact |
| R016 | 3 | Explicit boundary for module Identity and Authentication | identity | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R017 | 3 | Explicit boundary for module User Management | users | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R018 | 3 | Explicit boundary for module Customer Profiles and Preferences | customer | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R019 | 3 | Explicit boundary for module Listener Applications | applications | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R020 | 3 | Explicit boundary for module Listener Verification and KYC | verification | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R021 | 3 | Explicit boundary for module Listener Training and Assessments | training | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R022 | 3 | Explicit boundary for module Listener Profiles | listenerprofiles | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R023 | 3 | Explicit boundary for module Discovery and Matching | discovery | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R024 | 3 | Explicit boundary for module Availability and Presence | presence | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R025 | 3 | Explicit boundary for module Calling and Session Management | calling | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R026 | 3 | Explicit boundary for module RTC Integration | rtc | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R027 | 3 | Explicit boundary for module Payments | payments | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R028 | 3 | Explicit boundary for module Financial Ledger | ledger | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R029 | 3 | Explicit boundary for module Listener Earnings | earnings | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R030 | 3 | Explicit boundary for module Payout Management | payouts | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R031 | 3 | Explicit boundary for module Referral Management | referrals | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R032 | 3 | Explicit boundary for module Trust and Safety | safety | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R033 | 3 | Explicit boundary for module Reporting and Blocking | reporting | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R034 | 3 | Explicit boundary for module Moderation | moderation | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R035 | 3 | Explicit boundary for module Support and Dispute Management | support | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R036 | 3 | Explicit boundary for module Administration and RBAC | administration | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R037 | 3 | Explicit boundary for module Audit Logging | audit | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R038 | 3 | Explicit boundary for module Notifications | notifications | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R039 | 3 | Explicit boundary for module Analytics | analytics | M1–M9 | ArchitectureTest: module ownership and public contracts; module-specific API/domain tests in roadmap |
| R040 | 4 | PostgreSQL authoritative; Redis only presence/availability TTL/queues/locks/limits/temp coordination | platform/owning modules | M1–M9 | AuthorityFailureIT: Redis restart/eviction cannot change money/call ownership; TTL tests |
| R041 | 4 | Normalized schema for every listed entity/reference vocabulary | platform/owning modules | M1–M9 | SchemaCoverageIT: entity register and ER to Flyway coverage, FK integrity and ownership |
| R042 | 4 | UUIDs, consistent timestamps, FKs, constraints and query indexes | platform/owning modules | M1–M9 | SchemaConstraintIT + ExplainPlanReview: UUID/time/FK violations, discovery/session query plans |
| R043 | 4 | Soft deletion only where appropriate; preserve financial and audit history | platform/owning modules | M1–M9 | DeletionRetentionIT: personal data erased, journals/audit immutable and retained, no cascading destruction |
| R044 | 4 | Never store raw payment card information | platform/owning modules | M1–M9 | SensitiveDataIT + schema/log inspection: provider references only |
| R045 | 4 | No raw KYC in general storage without documented legal requirement | platform/owning modules | M1–M9 | KycStorageIT: references/status only, no raw upload path |
| R046 | 4 | Flyway all schema changes; never Hibernate production auto-create | platform/owning modules | M1–M9 | MigrationPolicyCI: production validation and app role no DDL |
| R047 | 4 | ER diagram and relationship explanation before implementation | platform/owning modules | M1–M9 | DesignReview: DATABASE.md complete and approved before M1 |
| R048 | 5 | Mobile OTP request and verification | identity/users/administration | M2 | OtpIT: normalization, dispatch, expiry, attempts, consume once |
| R049 | 5 | JWT access tokens | identity/users/administration | M2 | JwtIT: issuer/audience/expiry/algorithm/key rejection and valid access |
| R050 | 5 | Refresh rotation, revocation and logout | identity/users/administration | M2 | RefreshRaceIT: one successor, replay family revoke, logout/logout-all |
| R051 | 5 | RBAC and account-state enforcement | identity/users/administration | M2 | AuthorizationMatrixIT: each role/permission + suspended/deleted/blocked capability negatives |
| R052 | 5 | Adult age gate | identity/users/administration | M2 | AdultGateIT: limited onboarding tokens never access marketplace before adult status |
| R053 | 5 | Versioned Terms, Privacy and Community Guidelines acceptance | identity/users/administration | M2 | ConsentIT: exact version/digest, missing/obsolete acceptance rejects capability |
| R054 | 5 | CUSTOMER, LISTENER_APPLICANT, LISTENER, MODERATOR, FINANCE_OPERATOR, ADMIN, SUPER_ADMIN roles | identity/users/administration | M2 | RoleSeedIT + AuthorizationMatrixIT: all seeded, correct access and denial |
| R055 | 5 | No self-elevation | identity/users/administration | M2 | PrivilegeEscalationIT: role fields ignored/rejected, protected grants cannot self-promote |
| R056 | 5 | Privileged administration supports MFA | identity/users/administration | M2 | StaffMfaIT: enrollment, challenge single-use, step-up/recovery, OTP-only denied |
| R057 | 5 | Phone numbers absent from customer/listener profile APIs | identity/users/administration | M2 | ProfilePrivacyIT: allowlisted serialization and nested responses/logs |
| R058 | 6 | Submit application and capture required details | applications/verification/training/listenerprofiles | M3 | ApplicationIT: ownership, validation, draft/submission lifecycle |
| R059 | 6 | Initiate identity and age verification, store provider reference and status | applications/verification/training/listenerprofiles | M3 | KycContractIT: authenticated callbacks, duplicate/failed/expired/underage outcomes |
| R060 | 6 | Complete training and pass scenario assessment | applications/verification/training/listenerprofiles | M3 | TrainingIT: required content versions, server scoring, policy-specific retake/pass rules |
| R061 | 6 | Submit voice introduction | applications/verification/training/listenerprofiles | M3 | VoiceUploadIT: ownership, media/size/duration validation, quarantine and review |
| R062 | 6 | Moderation submission and approve/reject | applications/verification/training/listenerprofiles | M3 | ApplicationReviewIT: incomplete submit/approve rejected, review reason and audit |
| R063 | 6 | Activate only fully approved listener capabilities | applications/verification/training/listenerprofiles | M3 | ListenerCapabilityIT: every missing prerequisite denies presence/calls; suspend invalidates approval |
| R064 | 6 | Replaceable KYC provider interfaces | applications/verification/training/listenerprofiles | M3 | ProviderBoundaryTest + KycContractIT: domain independent of vendor and production rejects dev adapter |
| R065 | 7 | Filter/rank on intent, language, dialect/accent and style | discovery/presence/reporting | M4 | DiscoveryQualificationIT: exact qualification joins, no unapproved fallback |
| R066 | 7 | Availability, reliability, quality, repeat preference | discovery/presence/reporting | M4 | RankingIT: eligible candidates scored using validated/versioned features and cold-start policy |
| R067 | 7 | Exclude unapproved, suspended, offline/unavailable and active-call listeners | discovery/presence/reporting | M4 | DiscoveryExclusionIT: each invalid status, stale presence and live reservations |
| R068 | 7 | Bilateral blocks excluded immediately | discovery/presence/reporting | M4 | BlockMatchRaceIT: either block direction and block/reservation race |
| R069 | 7 | Unqualified intent/language excluded | discovery/presence/reporting | M4 | QualificationIT: unrelated/missing qualifications cannot be rescued by ranking |
| R070 | 7 | Configurable ranking, weights not hardcoded throughout | discovery/presence/reporting | M4 | RankingConfigIT + architecture review: versioned config and deterministic score examples |
| R071 | 7 | Instant Match and proper unavailable state | discovery/presence/reporting | M4 | InstantMatchIT: one reservation, duplicate request, no candidate vs provider outage distinguished |
| R072 | 8 | Server state machine with all 12 specified states and valid transitions | calling/rtc | M6 | SessionStateTest: exhaustive allowed/forbidden matrix, outcome preserved after SETTLED |
| R073 | 8 | Unique session ID, short-lived RTC token | calling/rtc | M6 | RtcTokenIT: opaque UUID; TTL, room/user binding and state checks |
| R074 | 8 | Explicit listener accept/decline; one active call per listener | calling/rtc | M6 | AcceptRaceIT: assigned actor only; unique participant rows survive contention/Redis loss |
| R075 | 8 | Reject duplicate/stale acceptance | calling/rtc | M6 | StaleAcceptanceIT: expected version/epoch/deadline conflicts and timeout race |
| R076 | 8 | Only server-confirmed two-party media connection starts billing | calling/rtc | M6 | MediaEvidenceContractIT: signaling/client/one-party joins never open billable interval |
| R077 | 8 | Ringing and setup never billable | calling/rtc | M6 | BillingIntervalTest: all pre-ACTIVE paths zero, delayed join edge cases |
| R078 | 8 | Documented reconnect grace policy | calling/rtc | M6 | ReconnectPolicyIT: approved grace boundaries and excluded disconnect time, durable restart deadlines |
| R079 | 8 | Either participant can terminate | calling/rtc | M6 | TerminationIT: customer/listener end from ACTIVE/RECONNECTING, forced provider close and reservation quarantine |
| R080 | 8 | Audit every significant transition | calling/rtc | M6 | SessionAuditIT: sequential append-only transitions with source/actor/reason |
| R081 | 8 | Managed RTC abstraction; vendor capability evaluation; no custom low-level RTC | calling/rtc | M6 | RtcContractIT + provider selection review against REFERENCES.md acceptance criteria |
| R082 | 8 | Webhook signature verification and idempotency | calling/rtc | M6 | RtcWebhookIT: invalid/foreign/duplicate/reordered/stale-room events; provider-specific semantic dedup |
| R083 | 8 | Client timers display-only | calling/rtc | M6 | BillingAuthorityIT: submitted timer values cannot alter trusted duration/settlement |
| R084 | 9 | Immutable double-entry ledger | payments/ledger/earnings/payouts | M5–M7 | LedgerConstraintIT: balanced posting, no update/delete/append-after-post, reversal conservation |
| R085 | 9 | Customer payment transactions and balance only if approved | payments/ledger/earnings/payouts | M5–M7 | FundingGateIT: no live collection or spendable balance without scoped written approval |
| R086 | 9 | Call charges, listener earnings and platform revenue | payments/ledger/earnings/payouts | M5–M7 | SettlementIT: rate snapshot, exact allocation, one settlement/earning and balanced journal |
| R087 | 9 | Refunds and adjustments | payments/ledger/earnings/payouts | M5–M7 | RefundRaceIT: cumulative bounds, pending reservations, immutable reversal/adjustment and reason |
| R088 | 9 | Payout requests and settlement | payments/ledger/earnings/payouts | M5–M7 | PayoutRaceIT: eligible allocation, hold priority, unknown timeout and late-success idempotency |
| R089 | 9 | Financial reconciliation | payments/ledger/earnings/payouts | M5–M7 | ReconciliationIT: missing/extra/mismatched provider/bank entries become reviewed exceptions |
| R090 | 9 | Integer paise only, never floating point | payments/ledger/earnings/payouts | M5–M7 | MoneyPropertyTest: overflow/rounding/split residual conservation; API rejects fractional amounts |
| R091 | 9 | Immutable records; corrections via reversal/adjustment | payments/ledger/earnings/payouts | M5–M7 | ImmutabilityIT: direct SQL/API mutation denied, correction linked to original journal |
| R092 | 9 | Payment webhook, settlement, refund, payout callback idempotency | payments/ledger/earnings/payouts | M5–M7 | FinancialIdempotencyIT: repeat/cross-ID duplicate events, crash and retry, same key different payload |
| R093 | 9 | Never trust client payment/balance/duration/charge/earning/payout eligibility | payments/ledger/earnings/payouts | M5–M7 | FinancialAuthorityIT: manipulated client values ignored/rejected; provider and ledger determine results |
| R094 | 9 | Written Play 1:1 and Indian/RBI review before production wallet/collection | payments/ledger/earnings/payouts | M5–M7 | ComplianceGateIT + evidence review: production startup/endpoints blocked without scoped approval |
| R095 | 9 | Replaceable payment adapter/business model | payments/ledger/earnings/payouts | M5–M7 | PaymentPortContractIT: core calling/ledger unchanged across test funding strategies, no wallet-specific coupling |
| R096 | 10 | Report user; category and severity | reporting/safety/moderation | M4/M8 | ReportIT: ownership, allowed categories, severity policy, no call-audio attachment |
| R097 | 10 | Block and permitted unblock | reporting/safety/moderation | M4/M8 | BlockIT: idempotent bilateral exclusion and policy-controlled unblock |
| R098 | 10 | Moderation queue, assignment, resolution notes | reporting/safety/moderation | M4/M8 | CaseIT: assigned scopes, queue filters, action reason, audited transitions |
| R099 | 10 | Warnings and temporary restrictions | reporting/safety/moderation | M4/M8 | RestrictionIT: scope/time enforcement, expiry and policy version |
| R100 | 10 | Call suspension, account suspension and permanent bans | reporting/safety/moderation | M4/M8 | SafetyEnforcementIT: deny discovery/accept/tokens; force-end where scoped; ban cannot self-reactivate |
| R101 | 10 | Justified payout holds under documented rules | reporting/safety/moderation | M4/M8 | PayoutHoldRaceIT: rule/case/reason required, hold vs approval/dispatch ordering |
| R102 | 10 | Appeals | reporting/safety/moderation | M4/M8 | AppealIT: appellant ownership, independent review policy, no unauthorized state reset |
| R103 | 10 | Block immediately prevents future matching | reporting/safety/moderation | M4/M8 | BlockMatchRaceIT: commit linearization, cached candidate cannot bypass |
| R104 | 10 | Safety takes priority over growth/payout incentives | reporting/safety/moderation | M4/M8 | SafetyPrecedenceIT: ranking/referral/finance operations cannot override effective safety restriction |
| R105 | 10 | No recording or transcription | reporting/safety/moderation | M4/M8 | NoRecordingContractIT + schema/API inspection |
| R106 | 10 | Safety escalation without emergency/clinical claim | reporting/safety/moderation | M4/M8 | EscalationIT + playbook review: case ownership, severity and approved wording |
| R107 | 11 | User search; listener approval and verification status | administration/owning modules/audit | M2–M9 | AdminUserListenerIT: scoped search/private-data grant; prerequisite review cannot be bypassed |
| R108 | 11 | Rate/availability management and account restrictions | administration/owning modules/audit | M2–M9 | AdminProfileSafetyIT: future-effective rate snapshot, cannot force unapproved listener online |
| R109 | 11 | Report management | administration/owning modules/audit | M2–M9 | AdminModerationIT: permission/assignment and audited case outcome |
| R110 | 11 | Reconciliation, refund review and payout review | administration/owning modules/audit | M2–M9 | AdminFinanceIT: finance-specific permissions, idempotency, reason and hold precedence |
| R111 | 11 | Referral review, analytics and support | administration/owning modules/audit | M2–M9 | AdminOperationsIT: permission-specific endpoints, aggregate privacy and ticket ownership |
| R112 | 11 | Separate admin/moderator/finance permissions | administration/owning modules/audit | M2–M9 | AuthorizationMatrixIT: deny cross-role authority without explicitly protected grant |
| R113 | 11 | Every privileged operation actor/target/time/action/before/after/reason | administration/owning modules/audit | M2–M9 | AdminAuditIT: mandatory reason/version, derived actor, atomic redacted snapshots, failure rollback |
| R114 | 11 | Audit not editable through normal APIs | administration/owning modules/audit | M2–M9 | AuditImmutabilityIT: no update/delete routes, app SQL role denied |
| R115 | 12 | Versioned REST /api/v1 consistent naming | platform/all api packages | M1–M9 | OpenApiContractCI: route inventory and version prefix review |
| R116 | 12 | Request/response DTOs and Bean Validation | platform/all api packages | M1–M9 | ApiValidationIT + ArchitectureTest: invalid inputs, bounded fields, no JPA serializer exposure |
| R117 | 12 | Consistent errors and appropriate HTTP statuses | platform/all api packages | M1–M9 | ProblemDetailsIT: codes, safe errors, trace ID, stale/idempotency/throttle cases |
| R118 | 12 | Pagination and sorting | platform/all api packages | M1–M9 | PaginationIT: bounded pages, stable cursors, allowlisted sort/filter, no missing/duplicate ledger items |
| R119 | 12 | Authentication/authorization and rate limits | platform/all api packages | M1–M9 | ApiSecurityIT: auth/owner/permission/state matrix and real Redis rate-limit behavior |
| R120 | 12 | Required idempotency | platform/all api packages | M1–M9 | ApiIdempotencyIT: principal/operation/key isolation, replay and payload mismatch |
| R121 | 12 | OpenAPI docs | platform/all api packages | M1–M9 | OpenApiContractCI: request/response/status/error examples match executable API |
| R122 | 12 | Thin controllers, application/domain business logic | platform/all api packages | M1–M9 | ArchitectureTest + review: controllers map/validate/delegate only |
| R123 | 13 | Secure passwordless OTP throttling/expiry and JWT/refresh | identity/platform/owning modules | M1–M10 | OtpAbuseIT + JwtIT + RefreshRaceIT |
| R124 | 13 | Validation/rate limits/webhook signatures | identity/platform/owning modules | M1–M10 | ValidationIT + RedisRateLimitIT + ProviderSignatureContractIT |
| R125 | 13 | Environment secrets; never commit credentials | identity/platform/owning modules | M1–M10 | SecretScanCI + ConfigIT: placeholders only, missing secrets fail closed |
| R126 | 13 | Least privilege, audit, IDOR and privilege escalation protection | identity/platform/owning modules | M1–M10 | AuthorizationMatrixIT + AuditIT + DatabaseRoleIT |
| R127 | 13 | Secure upload validation | identity/platform/owning modules | M1–M10 | VoiceUploadIT: malicious/mismatched/oversized files, foreign object key, SSRF/path rejection |
| R128 | 13 | Transaction boundaries and concurrency | identity/platform/owning modules | M1–M10 | AtomicityIT + CallRaceIT + FinanceRaceIT: rollback and interleaving invariants |
| R129 | 13 | Graceful error handling | identity/platform/owning modules | M1–M10 | FailureInjectionIT: dependency timeouts, partial failure, safe problem response and retry/reconciliation |
| R130 | 14 | Business unit tests; repository and API integration tests | all modules | M1–M10 | CI reports require named unit/repository/HTTP suites beyond startup smoke |
| R131 | 14 | Auth/authz, roles and permissions tests | all modules | M1–M10 | AuthorizationMatrixIT for all seven roles, owner checks, MFA and suspended states |
| R132 | 14 | State machine/concurrent acceptance/availability races | all modules | M1–M10 | SessionStateTest + AcceptRaceIT + AvailabilityRaceIT on separate committed transactions |
| R133 | 14 | Duplicate webhooks, ledger consistency, refund idempotency | all modules | M1–M10 | ProviderWebhookIT + LedgerConstraintIT + RefundRaceIT real PG suites |
| R134 | 14 | Blocking and matching | all modules | M1–M10 | BlockMatchRaceIT + DiscoveryExclusionIT |
| R135 | 14 | Account deletion | all modules | M1–M10 | DeletionRetentionIT: revoke sessions, erase private data, retain immutable history and restore tombstones |
| R136 | 14 | PG/Redis integration, not exclusively mocks; critical settlement races | all modules | M1–M10 | TestcontainersCI + SettlementRaceIT: real dependencies required and missing suites visible |
| R137 | 15–16 | Read full SRS before code; requirements/module/architecture/ER/API/security/roadmap/decisions before implementation | engineering | M0–M10 | SourceReviewGate: full brief and SRS reviewed; proposed reconciliation delivered; explicit implementation approval pending |
| R138 | 15–16 | Map every mandatory requirement to module and eventual test | engineering | M0–M10 | TraceabilityReview: this register reconciled to separate SRS, then linked to test report/artifacts |
| R139 | 15–16 | Maven/packages/Compose/PG/Redis/Flyway/errors/logging/API foundation first | engineering | M0–M10 | M1 acceptance checklist in IMPLEMENTATION_ROADMAP.md |
| R140 | 15–16 | One module at a time: responsibility, entities, migration, logic, repositories, API, auth, tests, docs, regression | engineering | M0–M10 | PerModuleReviewGate: all artifacts and tests required before next module |
| R141 | 15–16 | Maintain seven named documentation files and ADRs | engineering | M0–M10 | DocsLinkCI + review: README/ARCHITECTURE/DATABASE/API/SECURITY/ROADMAP/TRACEABILITY and ADRs current |
| R142 | 15–16 | Completion only when all applicable mandatory requirements pass, APIs documented, concurrency/finance validated | engineering | M0–M10 | M10 review with real tests/provider evidence; no feature marked complete from docs |
| R143 | 15–16 | No Flutter or React yet; no whole backend dumped in one response | engineering | M0–M10 | ScopeReview: documents only now, incremental approved backend milestones later |
| R144 | 15–16 | Do not skip complexity, overengineer or introduce unnecessary abstractions | engineering | M0–M10 | DesignReview + trace coverage: explicit open decisions, small single deployment and narrow provider contracts |
| R145 | 15–16 | External interfaces with explicit dev adapters, never mock production integrations | engineering | M0–M10 | ProviderConfigIT: dev adapter identification and production rejection; sandbox contract gates |
| R146 | 15–16 | No invented business rules or silent SRS changes; document technical impact | engineering | M0–M10 | DecisionReview: versioned OPEN_DECISIONS.md, ADR review and explicit reconciliation |
| R147 | 15–16 | No security/financial correctness shortcuts or untested completion | engineering | M0–M10 | M10 acceptance: invariant/failure tests and pending decision blockers cannot be waived silently |
| R148 | 15–16 | First task deliver all 11 analysis items then stop for approval | engineering | M0–M10 | README deliverable index; no application source/build created; explicit approval pending |

Total baseline trace rows: **148**. No rows currently meet implementation completion criteria.

At each module gate add concrete source-code/migration/OpenAPI links, actual test method IDs, CI report references, unresolved decision IDs and status. Do not convert PLANNED to PASS until those artifacts exist and execute successfully. Supplied instructions to preserve finance/audit, prevent raw KYC/card storage and prohibit recording apply across every module, not only their primary owner.

## Foundation evidence links

Partial infrastructure coverage for R008–R015, R017–R018, R043, R115–R122, R124–R127, R130–R131 and R139 is documented in [BUILD_STATUS.md](docs/BUILD_STATUS.md), with actual class/suite names. These overlapping mappings do not mean JWT, WebSocket, FCM, product API rate limits, finance or role journeys are implemented. All other product verification remains planned; exact SRS IDs/priorities are unchanged.
