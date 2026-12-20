# Database design proposal

Implementation status: M1 foundation only. [Foundation details](docs/FOUNDATION.md) and [verification evidence](docs/BUILD_STATUS.md) distinguish running infrastructure from the planned product design below.

PostgreSQL is authoritative. UUID primary keys, UTC `timestamptz`, explicit foreign keys and deliberate delete policies throughout. Mutable aggregates have `version bigint` for optimistic concurrency; critical workflows also use row locks. Money uses checked `bigint` paise and ISO currency, initially INR. No production DDL is supplied before approval; these are logical entities and constraints to translate into Flyway migrations one tested module at a time.

## Identity, profiles and onboarding ER

```mermaid
erDiagram
  USERS ||--o{ USER_ROLES : has
  ROLES ||--o{ USER_ROLES : assigned
  ROLES ||--o{ ROLE_PERMISSIONS : grants
  PERMISSIONS ||--o{ ROLE_PERMISSIONS : included
  USERS ||--o{ AUTH_SESSIONS : authenticates
  AUTH_SESSIONS ||--o{ REFRESH_TOKENS : rotates
  USERS ||--o{ CONSENTS : accepts
  POLICY_VERSIONS ||--o{ CONSENTS : versioned
  USERS ||--o| CUSTOMER_PROFILES : owns
  CUSTOMER_PROFILES ||--o{ CUSTOMER_PREFERENCES : chooses
  USERS ||--o{ LISTENER_APPLICATIONS : submits
  LISTENER_APPLICATIONS ||--o{ VERIFICATION_RECORDS : verifies
  LISTENER_APPLICATIONS ||--o{ TRAINING_COMPLETIONS : requires
  TRAINING_MODULES ||--o{ TRAINING_COMPLETIONS : completes
  TRAINING_MODULES ||--o{ ASSESSMENTS : defines
  ASSESSMENTS ||--o{ ASSESSMENT_ATTEMPTS : evaluates
  LISTENER_APPLICATIONS ||--o{ ASSESSMENT_ATTEMPTS : attempts
  LISTENER_APPLICATIONS ||--o{ VOICE_ASSETS : introduces
  USERS ||--o| LISTENER_PROFILES : approved
  LISTENER_PROFILES ||--o{ LISTENER_LANGUAGES : speaks
  LANGUAGES ||--o{ DIALECTS : includes
  LANGUAGES ||--o{ LISTENER_LANGUAGES : qualifies
  DIALECTS o|--o{ LISTENER_LANGUAGES : optional
  LISTENER_PROFILES ||--o{ LISTENER_INTENTS : qualifies
  CONVERSATION_INTENTS ||--o{ LISTENER_INTENTS : available
  LISTENER_PROFILES ||--o{ LISTENER_STYLES : offers
  LISTENING_STYLES ||--o{ LISTENER_STYLES : described
  LISTENER_PROFILES ||--o{ LISTENER_TAGS : describes
  CONVERSATION_TAGS ||--o{ LISTENER_TAGS : tagged
  LISTENER_PROFILES ||--o{ AVAILABILITY_SLOTS : schedules
  LISTENER_PROFILES ||--o{ RATE_CONFIGURATIONS : priced
```

## Calls, finance and operations ER

```mermaid
erDiagram
  USERS ||--o{ SESSIONS : customer
  LISTENER_PROFILES ||--o{ SESSIONS : listener
  SESSIONS ||--o{ SESSION_EVENTS : transitions
  SESSIONS ||--o{ SESSION_PARTICIPANTS : connects
  SESSIONS ||--o{ ACTIVE_PARTICIPANTS : reserves
  SESSIONS ||--o{ RTC_ROOMS : provisions
  RTC_ROOMS ||--o{ RTC_PROVIDER_EVENTS : reports
  SESSIONS ||--o{ BILLABLE_INTERVALS : meters
  SESSIONS ||--o| SESSION_SETTLEMENTS : settles
  SESSIONS ||--o| RATE_SNAPSHOTS : freezes
  SESSIONS ||--o{ QUALITY_FEEDBACK : receives
  USERS ||--o{ PAYMENT_TRANSACTIONS : pays
  PAYMENT_TRANSACTIONS ||--o{ REFUNDS : reverses
  FINANCIAL_ACCOUNTS ||--o{ LEDGER_ENTRIES : holds
  JOURNALS ||--|{ LEDGER_ENTRIES : balances
  JOURNALS o|--o{ JOURNALS : reverses
  SESSION_SETTLEMENTS o|--o| JOURNALS : optionally_posts
  SESSION_SETTLEMENTS ||--o{ LISTENER_EARNINGS : allocates
  LISTENER_PROFILES ||--o{ LISTENER_EARNINGS : earns
  LISTENER_PROFILES ||--o{ PAYOUT_REQUESTS : requests
  PAYOUT_REQUESTS ||--o{ PAYOUT_ALLOCATIONS : reserves
  LISTENER_EARNINGS ||--o{ PAYOUT_ALLOCATIONS : funds
  PAYOUT_REQUESTS ||--o{ PAYOUT_ATTEMPTS : transfers
  PAYOUT_REQUESTS ||--o{ PAYOUT_HOLDS : restricts
  USERS ||--o{ REFERRALS : refers
  USERS ||--o{ REPORTS : reports
  USERS ||--o{ BLOCKS : blocks
  REPORTS ||--o{ MODERATION_CASE_REPORTS : attached
  MODERATION_CASES ||--o{ MODERATION_CASE_REPORTS : groups
  MODERATION_CASES ||--o{ MODERATION_ACTIONS : resolves
  MODERATION_ACTIONS ||--o{ RESTRICTIONS : enforces
  MODERATION_CASES ||--o{ APPEALS : challenged
  USERS ||--o{ SUPPORT_TICKETS : requests
  SUPPORT_TICKETS ||--o{ DISPUTES : disputes
  USERS ||--o{ NOTIFICATIONS : receives
  USERS ||--o{ ADMIN_AUDIT_RECORDS : acts
```

The two user references on sessions have distinct roles; the listener profile PK is the user's UUID. Blocks likewise reference blocker and blocked separately. An account may have both customer and listener roles, but self-calls are forbidden. An approved application activates one listener profile; application retries/history remain separate. A dialect belongs to one language, enforced even when selected through a join table.

## Entity register and key constraints

All tables below have UUID PKs unless stated, creation time and module ownership as documented in ARCHITECTURE. Immutable event tables do not have soft deletion or ordinary updates. Omitted audit columns here are not permission to omit them in migrations.

| Owner | Tables; essential columns / constraints |
|---|---|
| users | `users(account_state, adult_status, adult_verified_at, eligibility_version, deleted_at)`; private `user_contacts(user_id UNIQUE, phone_ciphertext, phone_lookup_digest UNIQUE, key_version)`; `policy_versions(kind, version, content_digest, effective_at)` UNIQUE(kind,version); `consent_records(user_id,policy_version_id,accepted_at,revoked_at)` history; `deletion_requests(user_id,status,legal_hold_reason)` |
| identity | `otp_challenges(phone_lookup_digest,purpose,challenge_digest,expires_at,attempts,consumed_at)` no plaintext code; `auth_sessions(user_id,device_ref,revoked_at,auth_epoch)`; `refresh_tokens(auth_session_id,family_id,token_digest UNIQUE,parent_id UNIQUE,expires_at,used_at,revoked_at)`; `mfa_credentials(user_id,type,credential_ref,encrypted_secret)` private staff data; `mfa_challenges(expires_at,consumed_at)` |
| administration | `roles(code UNIQUE)`; `permissions(code UNIQUE)`; `user_roles(user_id,role_id,granted_by,reason)` UNIQUE(user_id,role_id); `role_permissions(role_id,permission_id)` composite PK; authorization/security epoch belongs to user status contract |
| customer/catalog | `customer_profiles(user_id PK,display_name,locale)`; typed `customer_preferences(user_id PK,intent_id,preferred_style_id)` and join tables `customer_languages`, `customer_dialects`, `customer_tags`, `repeat_listener_preferences` with composite uniqueness; `languages(code UNIQUE)`, `dialects(language_id,code)` UNIQUE(language_id,code), `conversation_intents`, `conversation_tags`, `listening_styles` |
| applications | `listener_applications(user_id,status,submitted_at,reviewer_id,decision_reason,policy_version)`; `application_events(application_id,from_state,to_state,actor_id,reason)` append-only; one open application per user via partial unique index, history preserved |
| verification | `verification_records(application_id,provider,provider_reference UNIQUE within provider,status,age_over_18,verified_at,expires_at,reason_code)`; no raw KYC documents or general-storage document URLs |
| training | `training_modules(code,version,active)` UNIQUE(code,version); `training_completions(application_id,module_id,completed_at)` UNIQUE pair; `assessments(module_id,version,pass_policy_version)`; `assessment_questions`, `assessment_options`, `assessment_attempts(application_id,assessment_id,score,status,submitted_at)`, `assessment_answers(attempt_id,question_id,selected_option_id)`; keys prevent answers from another question/version |
| listenerprofiles | `listener_profiles(user_id PK,approved_application_id UNIQUE,display_name,bio,status,quality_projection,reliability_projection)`; `listener_languages(listener_id,language_id,dialect_id,qualification_status)` with dialect-language FK consistency; `listener_intents`, `listener_tags`, `listener_styles`; `voice_assets(application_id,object_key,mime,bytes,checksum,scan_status,review_status)`; `rate_configurations(listener_id,policy_version,effective_from,effective_to,paise_per_unit,unit_ms,currency)` nonnegative price, positive unit, nonoverlap of published effective ranges |
| presence | `availability_slots(listener_id,starts_at,ends_at,time_zone)` CHECK ends>starts; `listener_eligibility(listener_id PK,available_intent,status_version)` durable opt-in/capability gate only. Live `listener_presence` is a Redis hash+TTL, **not** a PostgreSQL online-truth table. Persist opt-in changes and historical presence events only for approved audit/analytics purposes; online status is never inferred from stale history |
| discovery | `ranking_configurations(version UNIQUE,weights,normalization,approved_by,effective_at)` versioned validated configuration; `match_attempts(customer_id,request_key,status,session_id,ranking_version)`; matching feature/projection data may be regenerated and cannot bypass live eligibility |
| calling | `sessions(customer_id,listener_id,state,outcome,version,requested_at,ring_deadline,connect_deadline,reconnect_deadline,ended_at,termination_reason)` customer != listener; `active_participants(user_id PK,session_id,reservation_epoch)` unique user across any role; `session_participants(session_id,user_id,role)` unique pair and UNIQUE(session_id,role) with only CUSTOMER/LISTENER; `session_events(session_id,sequence,from_state,to_state,actor_id,source,event_key,occurred_at)` UNIQUE(session_id,sequence), UNIQUE(session_id,event_key); `billable_intervals(session_id,start_at,end_at,start_evidence_id,end_evidence_id,revision)` CHECK end>=start, no overlap per session; `rate_snapshots(session_id UNIQUE,rate_version,billing_policy_version,unit_ms,paise_per_unit,split_policy_version,currency)`; `quality_feedback(session_id,author_id,rating,reliability_metadata)` unique author per session and participant check |
| rtc | `rtc_rooms(session_id,provider,provider_room_id,epoch,status)` UNIQUE(provider,provider_room_id); `rtc_provider_events(provider,event_id,room_id,participant_ref,event_type,provider_at,received_at,verification_status,payload_digest,processing_status)` UNIQUE(provider,event_id); normalized `rtc_connections(room_id,user_id,connection_epoch,joined_at,left_at)` unique provider connection; raw callback payloads minimized, private, retention controlled |
| payments | `compliance_approvals(scope,version,evidence_ref,approved_by,effective_at,expires_at)` no generic unchecked enabled flag; `payment_transactions(user_id,provider,provider_payment_ref,amount_paise,currency,state,idempotency_key)` unique provider reference/key; `payment_events`, `funding_authorizations(session_id UNIQUE,provider_ref,authorized_paise,state,expires_at)`, `refunds(payment_id,amount_paise,state,idempotency_key UNIQUE)`, `refund_events`; all mutations have append-only histories, provider state is a projection |
| ledger | `financial_accounts(owner_user_id nullable,code,currency,account_type,normal_side,status)` unique owner/code/currency with explicit system-account uniqueness; `journals(business_type,business_id,idempotency_key UNIQUE,reversal_of,posted_at,currency,reason)` immutable; `ledger_entries(journal_id,line_no,account_id,side,amount_paise)` UNIQUE(journal_id,line_no), positive amounts, account/journal currency equality; `account_balances(account_id PK,version,debit_total,credit_total)` rebuildable locked projection; `session_settlements(session_id UNIQUE,journal_id UNIQUE nullable,billable_ms,charge_paise,calculation_version,evidence_digest)` immutable |
| earnings/payouts | `listener_earnings(settlement_id,listener_id,amount_paise,journal_id)` UNIQUE(settlement_id,listener_id), immutable; `payout_requests(listener_id,amount_paise,currency,state,idempotency_key)`; `payout_allocations(payout_id,earning_id,amount_paise)` aggregate allocation cannot exceed eligible earning, enforce under locked earning/account; `payout_attempts(payout_id,provider,transfer_ref,status)` unique provider reference; `payout_holds(listener_id,case_id,reason,rule_version,starts_at,ends_at)` retained history |
| referrals | `referrals(referrer_id,referred_id UNIQUE,code,status,policy_version)` no self-reference; `referral_reviews`, `referral_awards(referral_id,award_type,journal_id)` uniqueness against duplicate award; no incentives until policy approved |
| reporting | `reports(reporter_id,subject_user_id,session_id nullable,category_id,severity,status)`; `report_categories(code,severity_policy_version)`; `blocks(blocker_id,blocked_id,active,version)` UNIQUE pair, blocker!=blocked; `block_events(block_id,action,actor_id,occurred_at)` retained history; `reporting_session_participants(session_id,user_id,role)` event-fed ownership projection, UNIQUE(session_id,user_id) |
| safety/moderation | `moderation_cases(assignee_id,status,severity)`; `moderation_case_reports(case_id,report_id)` composite PK; `moderation_actions(case_id,actor_id,action,reason,policy_version)` append-only; `restrictions(user_id,scope,source_action_id,starts_at,ends_at,status)`; `appeals(case_id,appellant_id,status,reviewer_id,reason)`; `safety_escalations(case_id,owner_id,priority,status)` without recording content |
| support | `support_tickets(requester_id,session_id,status,assignee_id,category)`; `support_notes(ticket_id,author_id,visibility,body)` access-controlled, contact data filtered; `disputes(ticket_id,payment_id nullable,session_id,refund_review_id,status)`; `refund_reviews(request_id,reviewer_id,reason,status)` |
| audit/notifications | `admin_audit_records(actor_id,target_type,target_id,action,occurred_at,before_redacted,after_redacted,reason,request_id)` immutable; `notifications(recipient_id,type,payload_ref,status)`; `device_registrations(user_id,token_ciphertext,platform,revoked_at)`; `notification_attempts(notification_id,channel,status)` |
| platform/analytics | `outbox_events(event_type,aggregate_id,sequence,payload,status,next_attempt_at)`; `inbox_events(provider,event_id,payload_digest,status)` UNIQUE(provider,event_id); `idempotency_records(principal_id,operation,key,request_digest,response_ref,status)` unique scope; `job_claims(job_type,aggregate_id,deadline,lease_until)`; `reconciliation_runs`, `reconciliation_items(provider_ref,expected_paise,observed_paise,status)`; `analytics_daily(date,dimension_key,metric,value)` no content/PII export by default |

Provider payment/transfer identifiers are opaque references, never raw bank/card credentials. Payout beneficiary data should be provider-tokenized and privately referenced; bank details are not in public profiles. Generic audit target IDs intentionally do not have cascading target FKs, allowing audit survival after legitimate personal-data deletion. User IDs can remain pseudonymous anchors for finance/audit under an approved retention policy.

## Constraint and query design

- Finance posting: database-enforced per-journal debit/credit equality using deferred constraint triggers or a reviewed posting function; cross-row SUM cannot be enforced by a simple CHECK. App role has no UPDATE/DELETE on journals/entries and cannot add entries to a posted journal. Posting permits complete journal insertion only; privileged migration role remains separately controlled. Full reversal uniqueness and partial-adjustment limits are checked under locks.
- Calls: the active participant table covers both roles and reserves from request through terminal call outcome; PK(user_id) is the final concurrency fence. Session participant count/roles are validated transactionally plus constraints. Safety and eligibility locking share a deterministic ordering.
- Discovery indexes: listener status/qualification joins on `(language_id,dialect_id,listener_id)`, `(intent_id,listener_id)`, style/tag joins; active availability `(listener_id,starts_at,ends_at)`; bilateral block pair and reverse `(blocked_id,blocker_id)`; Redis candidate intersection, followed by database revalidation. Scale-dependent projections/index tuning requires actual query plans.
- Session indexes: `(customer_id,requested_at DESC,id)`, `(listener_id,requested_at DESC,id)`, partial deadline indexes on pending state, `(session_id,sequence)` and provider room/event lookups. Cursor pagination uses `(timestamp,id)` stable ordering.
- Finance indexes: `(account_id,journal_id)` entry lookup, posting time+ID journal cursor, payment/transfer provider IDs UNIQUE, pending payout/reconciliation status. All referencing FKs used in joins/deletion have supporting indexes where required; low-cardinality-only indexes are avoided.
- Soft deletion is limited to public profiles/accounts and optional configuration retirement. Reports/restrictions retain status history. Financial/audit/settlement facts never soft-delete or cascade-delete. Raw contact/voice/device/personal data is erased or anonymized on approved deletion while references needed for legal holds remain access-restricted.
- There is no PostgreSQL-to-Redis dual-write atomicity claim. Outbox invalidation plus eligibility versions and authoritative rechecks make stale cached candidates harmless.

Migrations seed fixed roles/permissions/catalog versions explicitly, never random production demo users. Flyway is the only schema change path; Hibernate validates. Production migration tests cover clean install, upgrade, constraints, rollback-compatible deploy strategy and database privilege separation.

## SRS v1.0 schema amendments

The following logical entities/fields extend the proposed register and must be included in ER/migrations for affected modules. No DDL is implemented.

- `customer_profiles.avatar_catalog_id` references approved `avatar_catalog` assets, no customer media upload. Seed four SRS listening styles as versioned reference data. Users retain adult-confirmation evidence before account creation; phone OTP challenge may exist before account.
- `public_deletion_requests(opaque_receipt_digest, contact_lookup_digest, ownership_challenge_ref, verified_user_id nullable, state, submitted_at)` protects public flow; bind verified identity before erasure. Private deletion/hold disclosure references current retention policy. `account_state_events(user_id,from_state,to_state,actor_id,reason,occurred_at)` append-only; lifecycle vs role mapping is C09.
- `session_quotes(customer_id,listener_id,rate_version,billing_policy_version,tax_policy_version,disclosure_version,authorized_limit_paise,expires_at)` immutable; `sessions.quote_id` FK and explicit `connected_at`, requested `intent_id`, `language_id`, optional `dialect_id`, and `style_id`; language/dialect consistency enforced. `rate_snapshots` freezes approved quote no later than acceptance; any earlier freeze is subject to quote-expiry review. Proposed `session_closures` and separate dispute/adjustment workflows require C02 approval before migration.
- `funding_reservations(session_id UNIQUE,account_or_authorization_ref,ceiling_paise,consumed_paise,released_paise,version)` has nonnegative checked amounts and consumed+released≤ceiling. Authoritative `spending_fences(session_id UNIQUE,stop_at,maximum_charge_paise,policy_version)` persists stop control; provider delay cannot make customer balance negative. Selected funds-flow details remain classification-gated.
- `payout_beneficiaries(listener_id,provider,destination_token,masked_destination,identity_status,bank_upi_status,tax_check_status,verified_at,expires_at)`; no raw bank/UPI credentials in profiles/general storage. `payout_terms_versions(threshold_paise,frequency,deduction_policy_ref,cutoff_policy_ref,effective_at)` immutable and `payout_terms_acknowledgements(listener_id,version_id,acknowledged_at)` UNIQUE pair.
- `earning_lifecycle_events(earning_id,state,amount_paise,source_ref,occurred_at)` append-only, with state/allocation projection for pending/available/payout-requested/paid/held/reversed. Immutable earning facts do not change when eligibility changes; allocation locks enforce partial payout/hold/reversal conservation.
- `referral_policy_versions(level_limit CHECK = 1,cap_paise,milestone_definition,quality_policy_ref)`; `referral_milestone_evidence(referral_id,verification_ref,activity_ref,review_status,reviewer_id)`; `referral_cap_allocations(policy_id,scope_key,reserved_paise,version)` locked to enforce defined cap scope; monetary cap scopes/values await sign-off.
- `fraud_flags(subject_user_id,session_id nullable,signal_type,rule_version,severity,status,evidence_metadata_ref)`, `fraud_reviews(flag_id,reviewer_id,decision,reason)`, minimized `device_risk_links`/source-attribution records with approved purpose/retention. No speech/content analytics. Privileged fraud-rule configuration is versioned/audited.
- `reports.description` private bounded text; `moderation_cases.sla_policy_version`, `due_at`, `escalation_owner`; append-only `sensitive_access_events(actor_id,resource_type,resource_id,action,reason,occurred_at)` for evidence/report views and actions, separate from before/after mutation audit.
- `policy_translations(policy_version_id,locale,content_digest,published_at)` UNIQUE(policy_version_id,locale), Hindi and English critical text; all seven launch policy families versioned. `analytics_events(event_id UNIQUE,event_type,subject_pseudonym,source_channel,occurred_at,schema_version)` plus immutable source events, aggregate builds and purpose-limited attribution; avoid unbounded client-supplied event names.

```mermaid
erDiagram
  USERS ||--o{ PUBLIC_DELETION_REQUESTS : verified_owner
  AVATAR_CATALOG o|--o{ CUSTOMER_PROFILES : selects
  SESSIONS o|--|| SESSION_QUOTES : references
  SESSIONS ||--o| FUNDING_RESERVATIONS : reserves
  SESSIONS ||--o| SPENDING_FENCES : bounds
  LISTENER_PROFILES ||--o{ PAYOUT_BENEFICIARIES : verifies
  LISTENER_PROFILES ||--o{ PAYOUT_TERMS_ACKNOWLEDGEMENTS : acknowledges
  PAYOUT_TERMS_VERSIONS ||--o{ PAYOUT_TERMS_ACKNOWLEDGEMENTS : discloses
  LISTENER_EARNINGS ||--o{ EARNING_LIFECYCLE_EVENTS : transitions
  REFERRALS ||--o{ REFERRAL_MILESTONE_EVIDENCE : qualifies
  REFERRAL_POLICY_VERSIONS ||--o{ REFERRALS : governs
  USERS ||--o{ FRAUD_FLAGS : reviewed
  FRAUD_FLAGS ||--o{ FRAUD_REVIEWS : resolves
  POLICY_VERSIONS ||--o{ POLICY_TRANSLATIONS : localizes
```

A quote may exist before a session: enforce one quote per session and zero-or-one session per consumed quote; expiration/reuse policy belongs to quote admission. Public deletion request verified owner is nullable until ownership proof; this is not permission for user enumeration or deleting an unverified account. Account lifecycle/closure mapping remains a design decision; do not encode unresolved enum transitions in migrations.

## M1 implemented schema

Only `platform.outbox_events` and Flyway's own schema history currently exist. Actual DDL: `src/main/resources/db/migration/V1__platform_outbox.sql` and `V2__pending_outbox_index.sql`. Event IDs are UUIDs, payload is a bounded application-validated JSON object stored in JSONB, timestamps are UTC-capable and pending delivery uses a partial index. Runtime SELECT/INSERT grants are separated from migrator ownership. There is no outbox publishing worker, product schema, financial ledger or customer data yet. The earlier broader outbox/inbox/job/idempotency register is future scope, not implemented tables.
