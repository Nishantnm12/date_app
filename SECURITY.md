# Security and authorization proposal

Implementation status: M1 foundation only. [Foundation details](docs/FOUNDATION.md) and [verification evidence](docs/BUILD_STATUS.md) distinguish running infrastructure from the planned product design below.

## Identity and adult eligibility

Phone OTP proves control of a phone number, not age, identity or permission. Request endpoints use normalized E.164 numbers, generic anti-enumeration responses and layered per-number/device/network/global limits. Use a replaceable SMS port. Challenges expire, have bounded attempts, are purpose-bound and consumed atomically; store a keyed digest, not a plaintext or plain unsalted low-entropy hash. Exact TTL/cooldown/attempt limits are proposed configuration values awaiting abuse/usability review. Development OTP delivery is explicitly local/test-only, never a universal bypass and never enabled with production credentials.

Verification may return a limited onboarding credential that can only accept policies and supply age proof/attestation. No marketplace JWT capabilities until adult eligibility, current versioned Terms/Privacy/Guidelines and account state are valid. Record how adulthood was established; customer self-attestation versus assurance-provider verification is an unresolved business/legal decision. Listener age/identity verification is a mandatory separate prerequisite. Underage and uncertain/failed verification cannot activate listening.

Use established JWT libraries with allowlisted algorithms, issuer/audience/expiry/not-before validation and rotation through managed keys. Short access TTL, opaque high-entropy refresh tokens stored only as digests; bind token family to device session. Refresh locks the family, consumes the old token and creates exactly one successor. Reuse revokes the family, including concurrent replay. Mobile clients serialize refresh and use secure OS storage. Logout revokes refresh/device session and invalidates privileged/live capabilities through authoritative status checks; do not promise instant access-token revocation from expiry alone.

Token subject is opaque UUID; claims exclude phone, KYC, balance and trusted billing state. Check current security epoch, active state, required consent and scope on protected operations. Redis may accelerate invalidation but database validation on sensitive commands is decisive; unsafe cache lag must not let a suspended user start/accept/join a call. No client-supplied role or administrative actor accepted.

## Staff access and permission matrix

All privileged staff access requires MFA, enrollment/recovery controls, short sessions, step-up for role grants and financial actions, and audited break-glass bootstrap outside normal public APIs. Prefer WebAuthn using established libraries, with an approved recovery mechanism; alternative TOTP policy remains a decision. OTP alone cannot produce a privileged token. Staff browser authentication uses secure HttpOnly SameSite cookies/BFF or an equivalently reviewed approach; if cookies carry credentials, enforce CSRF defenses. Never place tokens in URLs or browser localStorage by default.

| Role | Allowed baseline | Forbidden without separately authorized grants |
|---|---|---|
| CUSTOMER | Own profile/preferences/sessions/payments/reports/support | Listener activation, others' private records, staff APIs |
| LISTENER_APPLICANT | Own application/verification/training/voice upload | Presence, incoming paid calls, self-approval |
| LISTENER | Own approved listener profile, availability, accept/decline, earnings/payout requests | Approval/rate/earnings/balance edits |
| MODERATOR | Assigned reports/cases, safety restrictions, appeals as granted | Transfers/refunds/role grants or unrestricted financial/PII access |
| FINANCE_OPERATOR | Reconciliation, reviewed refunds/payouts, scoped finance data | Removing safety restrictions or granting roles |
| ADMIN | User/support/listener/training/rate operations as explicit permissions | Implicit finance authority, self-promotion, audit editing |
| SUPER_ADMIN | Controlled RBAC/bootstrap and explicitly granted privileged operations | Financial/audit history mutation; overriding fixed safety/financial invariants |

Permissions are explicit persisted grants, not role-name string checks scattered across controllers. Role composition can add authority only through protected staff workflows; self-grants and self-elevation are disallowed. Listener capability activation is a dedicated system workflow upon prerequisites plus moderator approval, not a public role-grant endpoint. Whether finance requires maker/checker approvals is an open policy; architecture supports separate reviewer/executor.

Method authorization + application ownership checks + repository scoping protect IDOR. Session tokens/receipts/feedback only for participants, KYC only the applicant/authorized reviewers, earnings only the listener/scoped finance staff. Discoverable profile DTOs exclude phone numbers, DOB, legal names unless expressly approved, KYC references, payout identifiers and private reports. Admin phone search requires a distinct permission and access audit.

## Webhooks and provider isolation

Use each provider's supported signature-verification library/contract and exact required payload canonicalization. Preserve original bytes when the contract requires them. Validate signature, timestamp/freshness where supported, project/tenant binding, provider reference, event type and participant/room epoch before domain handling. Signature-valid is not automatically authorized for any session. Scope deduplication by provider/project/event ID plus semantic connection identifiers when vendor retries can change IDs. Authenticated replay returns safe acknowledgement without reapplying effects. Unknown/bad signatures do not create business facts. Acknowledge real events after durable inbox write, then process asynchronously; if persistence fails, signal retry. Provider handshake challenges follow separately documented minimal verification rules.

FCM credentials, SMS/KYC/RTC/payment keys and signing material come from environment-backed secrets in development and managed secret storage in production. Payment adapters and financial production endpoints fail closed without approved funds flow/store/legal evidence. Developer adapters are separate profiles, labelled in API/docs/logging and prohibited by production startup validation; no silent fallback.

## Data, abuse controls and upload security

TLS at ingress and to sensitive dependencies; encrypted database/backups/object storage, field-encrypted private phone/contact data with a separately managed lookup digest and key version. No raw card storage. KYC is provider-hosted; persist only reference, minimal status/age attestation and retention-approved metadata. Secure provider beneficiary references instead of general-storage bank details. No phone, OTP, token, authorization header, KYC payload or support body in logs/traces/audits. Audit before/after values use field allowlists/redaction; never duplicate secrets into immutable history.

Voice introductions use scoped signed uploads with fixed byte/duration/media limits, server-side decoding/MIME validation, malware/quarantine workflow, object-level ownership, restricted storage ACLs and moderation before publication. Exclude arbitrary URL import/SSRF, path traversal, active content and all conversation-audio attachments. Support/report schemas do not accept recorded calls.

Blocks are bilateral matching filters regardless of who initiated. Apply rate limits to auth, discovery, session attempts, uploads, reporting, admin and callbacks with separate quotas; ensure trusted proxy IP handling. Validate bounded text/collections, safe output escaping, allowed profile fields, CORS allowlist and restrictive object URLs. WebSocket subscriptions derive user topics on the server and revalidate expiration/restrictions.

Account deletion revokes sessions/presence/call eligibility promptly, schedules personal-data erasure under approved retention/legal holds and preserves minimal pseudonymous immutable finance/audit evidence. Restore procedures reapply deletion tombstones so backups do not resurrect public profiles. Retention, grievance obligations and cross-border data handling require counsel-reviewed decisions before launch.

## Audit and incident response

Each privileged action commits actor, action, target, server timestamp, reason, redacted before/after and request correlation atomically. Staff cannot edit audit records using normal API/database roles; controlled evidence exports have independent access logs and retention. Infrastructure administrators remain a distinct trust boundary; restricted exports/immutable backup storage provide additional tamper evidence without claiming absolute tamper-proof storage.

Safety escalation creates assigned, time-tracked operational cases without clinical diagnosis or emergency-service promises. Scope and referral wording need an approved playbook. Alerts cover abuse, repeated auth failures, unexpected provider recording/transcription activation, missing billing evidence, stuck financial operations and reconciliation discrepancies. Runbooks specify stop-new-calls, force-end, disable-collection, revoke provider keys, recovery and evidence handling. No automatic surveillance of conversation content is proposed.

## SRS v1.0 release and evidence controls

FR-ACC-002 requires neutral confirmation of adulthood before account creation, plus applicable Play adult/minor-access settings in release review. An OTP challenge proves phone control and may precede account creation; it must not silently create an eligible account before adult confirmation. SRS age-assurance review is SHOULD, while the user's adult-only boundary is mandatory. Never label self-declaration as strong verified identity.

Public web account deletion must be reachable without installing the app, with ownership verification before destructive action, generic anti-enumeration responses, abuse limits and disclosed retention/holds. Public support/grievance information is accessible without exposing private complaints. Customer avatar selection uses an approved catalog, not customer media upload. Never request contacts/location permission by default; Android permission review remains future client work.

Every sensitive report/evidence view/action records actor/resource/action/time/reason under §8, alongside immutable mutation audit. Fraud signals use minimized account/device/payment/session metadata with approved purpose and retention; no covert content recording or clinical inference. Staff finance access cannot edit source call events or identity verification. Payout destinations require approved provider identity/bank/UPI checks and tokenization. Policy and critical safety/payment messages require versioned Hindi and English content.

Before launch approve the nonclinical crisis protocol and verify India-specific resources through the authorized resource workflow; this reconciliation does not publish or guess helpline details. Operational ownership, case SLA and actual coverage must be staffed. Legal commencement dates quoted inside the SRS remain source claims pending current counsel review; no regulatory sign-off has been inferred.
