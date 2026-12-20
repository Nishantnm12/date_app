# API endpoint inventory proposal

Implementation status: M1 foundation only. [Foundation details](docs/FOUNDATION.md) and [verification evidence](docs/BUILD_STATUS.md) distinguish running infrastructure from the planned product design below.

All paths below are relative to **`/api/v1`**. This is an inventory, not an implemented OpenAPI contract. Foundation produces version-controlled OpenAPI schemas and Swagger UI restricted in production. JSON request/response DTOs, Bean Validation and Problem Details errors; JPA entities never cross the API boundary. Policy-dependent fields will be finalized after decisions/SRS reconciliation.

Notation: `SELF` owner, `C` eligible customer, `A` applicant, `L` approved listener, `P:name` explicit staff permission plus MFA, `PROVIDER` authenticated provider webhook. Public authentication endpoints still have abuse controls. Staff permissions are also account/resource checked; role names alone never authorize cross-user access.

| Owner | Method and route | Access / important contract |
|---|---|---|
| identity | POST `/auth/otp/requests` | Public; normalized phone + purpose, generic accepted response, throttled |
| identity | POST `/auth/otp/verifications` | Public challenge+code, single consumption; existing account or limited onboarding token |
| identity | POST `/auth/refresh` | Opaque refresh credential, atomic rotation/reuse detection |
| identity | POST `/auth/logout`; POST `/auth/logout-all` | SELF; revoke session/family or all sessions |
| identity | GET `/me/auth-sessions`; DELETE `/me/auth-sessions/{id}` | SELF device session management |
| identity | POST `/admin/auth/mfa/challenges`; POST `/admin/auth/mfa/verifications` | Staff identity, short-lived scoped challenge |
| identity | POST `/admin/me/mfa/enrollments`; POST `/admin/me/mfa/enrollments/{id}/confirmation`; DELETE `/admin/me/mfa/enrollments/{id}` | Controlled enrollment/removal, step-up and recovery policy |
| users | POST `/onboarding/age-attestations`; POST `/onboarding/consents`; POST `/onboarding/completion` | Limited onboarding token; no marketplace privileges before eligibility |
| users | GET `/policies`; GET `/policies/{kind}/{version}` | Public current/versioned documents and content digest |
| users | GET `/me`; PATCH `/me/profile`; GET `/me/consents`; POST `/me/consents` | SELF, allowed fields only; no role/state changes |
| users | POST `/me/deletion-requests`; GET `/me/deletion-requests/{id}` | SELF; reauthentication, immediate restriction and retention-aware workflow |
| customer | GET `/me/preferences`; PUT `/me/preferences` | C, typed intent/language/dialect/style/tags |
| customer | PUT `/me/repeat-listeners/{listenerId}`; DELETE same | C, preference cannot override hard eligibility |
| catalog | GET `/catalog/languages`; GET `/catalog/dialects`; GET `/catalog/intents`; GET `/catalog/tags`; GET `/catalog/listening-styles` | Authenticated eligible users; filter/version/cache headers |
| applications | POST `/listener-applications`; GET `/me/listener-applications`; GET `/me/listener-applications/{id}`; PATCH same | SELF applicant; lifecycle-aware fields, idempotent create |
| verification | POST `/me/listener-applications/{id}/verification-requests`; GET `/me/listener-applications/{id}/verification` | A ownership, provider hosted workflow; no raw document upload |
| training | GET `/me/listener-applications/{id}/training-modules`; POST `/me/listener-applications/{id}/training-completions` | A; server-required module versions |
| training | POST `/me/listener-applications/{id}/assessment-attempts`; GET `/me/assessment-attempts/{id}`; POST `/me/assessment-attempts/{id}/submission` | A, no answer keys in response; server scoring and retry policy |
| profiles | POST `/me/listener-applications/{id}/voice-upload-authorizations`; POST `/me/listener-applications/{id}/voice-assets` | A, constrained private upload + completion scan/review |
| applications | POST `/me/listener-applications/{id}/submission` | A; all prerequisites validated atomically |
| profiles | GET `/me/listener-profile`; PATCH same | L, public fields subject to moderation; rate/approval immutable to self |
| discovery | GET `/listeners`; GET `/listeners/{listenerId}` | C, safe public DTOs, qualification/language/intent filters, no phone/PII |
| discovery | POST `/instant-matches` | C; idempotency key; return matched session or explicit UNAVAILABLE (not a silently relaxed match) |
| presence | PUT `/me/listener-availability`; GET `/me/listener-availability`; POST `/me/listener-presence/heartbeat` | L; fully approved, restrictions checked; server TTL, no client timestamps trusted |
| presence | GET/POST `/me/availability-slots`; PATCH/DELETE `/me/availability-slots/{id}` | L ownership; scheduling does not make stale presence online |
| calling | POST `/sessions` | C; selected listener, intent/language, accepted rate version, idempotency key; reserve/REQUESTED |
| calling | GET `/sessions/{id}`; GET `/me/sessions` | Participant only; authoritative state/outcome/deadlines/display timing |
| calling | POST `/sessions/{id}/acceptance`; POST `/sessions/{id}/decline` | Assigned L only; request epoch/version and expiry, duplicate/stale conflict |
| calling | POST `/sessions/{id}/cancellation`; POST `/sessions/{id}/termination` | Participant; state-aware, idempotent; either may end active call |
| rtc | POST `/sessions/{id}/rtc-tokens` | Participant, accepted+eligible live session only; room/user/audio-limited short-lived grant |
| calling | POST `/sessions/{id}/feedback`; GET `/sessions/{id}/receipt` | Participant; one feedback per author, finalized receipt server-derived |
| payments | POST `/payment-orders`; GET `/me/payments`; GET `/me/payments/{id}` | SELF; **production blocked pending signed approval**, no client success endpoint |
| ledger | GET `/me/usage-balance`; GET `/me/financial-transactions` | SELF; **balance only if approved**, server projection of ledger |
| earnings | GET `/me/listener-earnings`; GET `/me/listener-earnings/summary` | L owner, settled/pending/held separated |
| payouts | POST `/me/payout-requests`; GET `/me/payout-requests`; GET `/me/payout-requests/{id}` | L, idempotent locked eligibility checks, gate provider transfers |
| referrals | GET `/me/referral-code`; POST `/me/referral-attributions`; GET `/me/referrals` | SELF; approved policy only, no assumed reward |
| reporting | POST `/reports`; GET `/me/reports`; GET `/me/reports/{id}` | SELF ownership; category/severity evidence metadata, no audio upload |
| reporting | PUT `/me/blocks/{userId}`; DELETE same; GET `/me/blocks` | SELF; immediate matching exclusion; unblock per policy |
| moderation | POST `/me/appeals`; GET `/me/appeals`; GET `/me/appeals/{id}` | SELF appellant; privacy-preserving case outcome |
| support | POST `/support-tickets`; GET `/me/support-tickets`; GET `/me/support-tickets/{id}`; POST `/me/support-tickets/{id}/notes` | SELF support interaction, never participant-to-participant DM |
| support | POST `/sessions/{id}/disputes`; GET `/me/disputes/{id}` | Participant; reason and immutable charge reference |
| notifications | PUT `/me/devices/{deviceId}`; DELETE same; GET `/me/notifications`; POST `/me/notifications/{id}/read` | SELF, FCM registration private and revocable |
| administration | GET `/admin/users`; GET `/admin/users/{id}` | P:user.read; phone search only with separate private-data permission/audit |
| administration | GET `/admin/roles`; GET `/admin/permissions`; POST `/admin/users/{id}/role-grants`; POST `/admin/users/{id}/role-revocations` | P:rbac.manage; super-admin controlled, no self-grants, protected bootstrap |
| applications | GET `/admin/listener-applications`; GET `/admin/listener-applications/{id}`; POST `/admin/listener-applications/{id}/decisions` | P:listener.review; approve/reject reason, prerequisites revalidated |
| verification | GET `/admin/listener-applications/{id}/verification` | P:verification.read; minimal provider status, no raw documents |
| training | POST `/admin/training-modules`; POST `/admin/assessments`; POST `/admin/training-modules/{id}/versions` | P:training.manage; immutable published versions |
| profiles | POST `/admin/listeners/{id}/rate-configurations`; GET same; POST `/admin/listeners/{id}/profile-decisions` | P:listener.rate.manage / listener.review; future-effective rates, reason |
| presence | GET `/admin/listeners/{id}/availability`; POST `/admin/listeners/{id}/availability-actions` | P:availability.manage; cannot override approval or ban |
| safety | POST `/admin/users/{id}/restriction-actions`; GET `/admin/users/{id}/restrictions` | P:safety.enforce; warnings/time restriction/call suspension/account suspension/ban as scoped actions |
| moderation | GET `/admin/reports`; GET `/admin/moderation-cases`; GET `/admin/moderation-cases/{id}`; POST `/admin/moderation-cases` | P:moderation.read / moderation.manage |
| moderation | POST `/admin/moderation-cases/{id}/assignments`; POST `/admin/moderation-cases/{id}/notes`; POST `/admin/moderation-cases/{id}/resolutions` | P:moderation.manage; action reason, case version, auditable |
| moderation | GET `/admin/appeals`; POST `/admin/appeals/{id}/decisions`; POST `/admin/moderation-cases/{id}/escalations` | P:appeal.review / safety.escalate |
| finance | GET `/admin/reconciliations`; POST `/admin/reconciliations`; GET `/admin/reconciliations/{id}/items`; POST `/admin/reconciliation-items/{id}/resolutions` | P:finance.reconcile; discrepancies never auto-forgiven |
| finance | GET `/admin/refund-reviews`; POST `/admin/refund-reviews/{id}/decisions`; POST `/admin/payments/{id}/refunds` | P:refund.review / refund.execute; idempotent, reason, limits |
| payouts | GET `/admin/payout-requests`; POST `/admin/payout-requests/{id}/decisions`; POST `/admin/listeners/{id}/payout-holds`; POST `/admin/payout-holds/{id}/releases` | P:payout.review / payout.hold; documented safety rule and reason |
| referrals | GET `/admin/referral-reviews`; POST `/admin/referral-reviews/{id}/decisions` | P:referral.review |
| support | GET `/admin/support-tickets`; GET `/admin/support-tickets/{id}`; POST `/admin/support-tickets/{id}/assignments`; POST `/admin/support-tickets/{id}/resolutions`; POST `/admin/support-tickets/{id}/notes` | P:support.manage, assigned scope; no unrestricted PII export |
| analytics | GET `/admin/analytics/{approvedReport}` | P:analytics.read; allowlisted aggregate reports, minimized data |
| audit | GET `/admin/audit-records`; GET `/admin/audit-records/{id}` | P:audit.read; append-only, no update/delete API |
| payments | POST `/webhooks/payments/{provider}`; POST `/webhooks/payouts/{provider}` | PROVIDER signatures + durable dedup, compliance environment gate |
| verification | POST `/webhooks/kyc/{provider}` | PROVIDER signature + state/reference/tenant binding |
| rtc | POST `/webhooks/rtc/{provider}` | PROVIDER signature + room/participant epoch binding, not mobile bearer auth |
| notifications | GET `/realtime` (WebSocket upgrade) | Authenticated user channel; server-authorized subscriptions, no arbitrary user topics |

## Transport semantics

Creation normally returns 201 + Location; async work 202 + operation reference; resource reads 200; successful deletion/revocation 204. Validation 400 (or 422 for documented semantic failures), authentication 401, authorization 403, privacy-preserving missing resource 404, stale state/idempotency mismatch 409, expired eligible operation 410 where documented, throttling 429 + Retry-After, unavailable dependency 503. Instant Match unavailable is a documented domain response, distinct from infrastructure failure.

Problem Details include stable `code`, `traceId`, safe `detail`, field violations and optional retry time, never stack traces, phone existence or provider secrets. Paginated endpoints default bounded page sizes; allowlisted sorting/filtering. Stable cursors for session/ledger/audit history, bounded offset pagination acceptable for small admin queues. No arbitrary SQL/property sorting.

Required idempotency keys: collection/order create, Instant Match, selected session request, settlement worker, refund create and payout request/transfer. Provider event uniqueness is durable. Acceptance deliberately returns 409 for duplicates/stale epochs per specification, rather than granting fresh side effects. All privileged mutations require reason and expected resource version, derive actor from authenticated context, and synchronously append redacted before/after audit in the business transaction.

Realtime events are versioned envelopes `{eventId,type,aggregateId,aggregateVersion,occurredAt,payload}`. Push is a wake-up hint with minimal data; clients fetch authoritative state. WebSocket reconnect uses cursor/state resync; it is not a messaging product, media channel or source of billing truth.

## SRS v1.0 endpoint and contract additions

These additions supersede omissions in the provisional inventory; routes remain proposed under `/api/v1` and need full OpenAPI contracts during implementation.

| Owner | Method and route | Access / contract |
|---|---|---|
| users | POST `/public/deletion-requests`; POST `/public/deletion-requests/{opaqueToken}/ownership-verification` | Public request path with ownership proof before destructive effect; generic response, OTP/rate limits, opaque receipt. Future public web page links here; no unauthenticated account deletion |
| support | GET `/public/support-information`; GET `/public/deletion-information` | Public published grievance/support contacts, process and retention exceptions; no private complaint data |
| calling/payments | POST `/session-quotes` | C; exact minute rate, disclosed taxes/charges/billing basis and funding limit; immutable quote reference required by session create; selected financial-model behavior gated |
| calling | POST `/sessions/{id}/heartbeat` | Participant only, liveness/display hint; never connection proof or billing authority |
| payouts | POST `/me/payout-beneficiary-verifications`; GET `/me/payout-beneficiary-verifications/{id}` | L; approved provider-hosted identity/bank/UPI workflow; store only token/status/masked destination |
| payouts | GET `/me/payout-terms`; POST `/me/payout-terms/acceptances` | L; versioned threshold/frequency/deductions/cutoff disclosure before listener accepts a call |
| safety/admin | GET `/admin/fraud-flags`; POST `/admin/fraud-flags/{id}/reviews` | Explicit fraud-review permission/MFA; metadata-only signals, reason and audit |
| administration | POST `/admin/catalog/{approvedKind}/versions`; POST `/admin/policies/{kind}/versions`; POST `/admin/ranking-configurations`; POST `/admin/fraud-rule-configurations`; POST `/admin/payout-terms/versions` | Scoped manage permission per kind, MFA, reason/expected version, versioned publication; cannot rewrite active rate/settled history |
| customer | GET `/catalog/avatars` | Authenticated approved asset choices; no customer arbitrary media uploads |

Safe profile DTO adds avatar reference plus all FR-LIS-006 approved public fields/badges. Report creation explicitly includes description/free text, category, subject, optional session and server timestamp/status; body is validated, private and not copied into ordinary logs. Moderation queue adds SLA/due time, evidence metadata and escalation status. Sensitive report/evidence reads are access-audited as required by SRS §8.

A future public web deletion page and separate visible Report/Block controls are release obligations, not completed by documenting API paths. Phaseable favourite/rebook/schedule contracts remain SHOULD; scheduling lifecycle/routes are deferred until separately scoped. Analytics routes use explicit allowlisted metric definitions in [SRS_SUPPLEMENT.md](docs/SRS_SUPPLEMENT.md). Public support/status never exposes another user's ticket; complaint tracking requires owner authentication or a scoped opaque proof.

## M1 actual HTTP surface

GET `/actuator/health/liveness` and `/actuator/health/readiness` are public dependency-detail-free probes. Readiness includes real PostgreSQL and Redis. GET `/v3/api-docs` and `/swagger-ui/index.html` are available in explicit local profile only; docs are disabled by default and refused in prod. Protected routes return safe 401 Problem Details; there is no runtime user, Basic/form login, JWT issuance or working product endpoint yet. Test fixtures under `/api/v1/_test/**` exist only in test sources and are absent from the packaged artifact. All business routes listed earlier remain proposed.
