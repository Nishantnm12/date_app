# Product and requirements analysis

## Source priority and scope

The supplied SRS v1.0 (all 18 sections) and original project brief have now both been reviewed. The SRS controls functional scope/priorities; the user brief controls explicit stack and workflow choices. Both outrank the reference product. See [reconciliation](SRS_RECONCILIATION.md) for ten unresolved interpretation/conflict items. This package remains proposed and awaits approval.

Adults in India discover approved listeners for private, paid, one-to-one audio conversations, initially Hindi/Hinglish. A role-aware Flutter Android application will eventually serve customers and listeners; a responsive administration console is a separate future client. Neither frontend begins now.

Customer journey: adult/consent gate → OTP sign-in → intent/language/preferences → eligible listener or Instant Match → transparent rate and funding eligibility → explicit listener acceptance → audio connection → server-metered conversation → receipt/feedback/report/support. When no listener qualifies, return an explicit unavailable result, never relax safety/language filters silently.

Listener journey: apply → identity/age verification → versioned training → scenario assessment → moderated voice introduction → review → approval/capability activation → online availability → explicit call decision → earnings → payout review. Applicant status alone grants no listener calling capability.

Operational journey: MFA-authenticated staff use permission-specific queues for verification, moderation, finance and support. Every privileged mutation includes a reason and durable audit event. Safety restrictions override matching, calls, referrals and payouts according to approved rules.

## Reference product observations

The [Sakhi Play listing](https://play.google.com/store/apps/details?id=com.mehphil.sakhi), inspected 2026-12-20, describes listener browsing/Instant Match, regional language selection, verification, report/block, and listener applications with flexible online hours. These support the discovery, presence, onboarding and safety domain boundaries. The listing also advertises video and is rated Teen; neither overrides our audio-only, adult-only requirements. It distinguishes listening from counselling and prohibits dating/sexual content, consistent with this project's boundaries.

Evidence is limited to the public listing; no authenticated app flows, live matching, prices, listener profile fields or internal architecture were observed. Listing claims are not independently verified security guarantees. Screenshots and copy cannot establish billing correctness or policy compliance. Do not infer wallet mechanics, gender restrictions, free trials, minimum call duration or incentives from the reference.

## Fixed boundaries

18+; respectful non-sexual conversation; no dating, escorting, public/group rooms, direct messaging, external contact exchange, clinical/medical advice or emergency-service claims. No recording, transcription or replay of conversations. A required voice introduction is a separate, deliberately uploaded profile asset, not a recording of a conversation.

Enforce boundaries through product copy, versioned consent, trained listeners, approved profile content, access controls, report/block/restriction paths and managed-RTC feature permissions. With no recording/transcription, spoken violations cannot be automatically inspected or fully prevented: train listeners to end/report, allow immediate blocking, and moderate metadata/reports without claiming content surveillance. A provider cannot prevent someone recording audio on a separate physical device; platform recording remains prohibited.

## Requirement classes and system invariants

- Identity: OTP proof, adult eligibility, active account, current consent and permissions are independently checked; profile responses never expose phones.
- Supply: verified age/identity, passed training/assessment, approved voice introduction and moderation are all required for activation. A later suspension removes capabilities immediately.
- Matching: qualification and bilateral blocks are hard filters; ranking applies only afterward. Rates, ranking configuration and policy versions are snapshotted where needed.
- Calling: durable exclusivity, explicit listener acceptance, legal state transitions, auditable server events, no setup billing, no authority delegated to client timers.
- Money: integer paise, immutable balanced journals, server truth, idempotent settlement/refund/payout, reconciliation, legal/store review before live collection or stored value.
- Operations: least privilege, MFA, auditable changes, reliable notifications, recovery, privacy deletion without deleting required finance/audit evidence.

The [traceability register](../REQUIREMENT_TRACEABILITY.md) maps mandatory clauses to an owning module and eventual verification. All entries are planned, not implemented. Ambiguous product policies remain decisions in the [decision register](OPEN_DECISIONS.md), rather than silent defaults.

## Quality attributes and measurement

Strong consistency for call ownership, state, settlement and ledger posting; eventual delivery for push, analytics and noncritical projections. Availability loss must fail safely rather than admit a second call or fabricate a balance. Recovery uses database deadlines, inbox/outbox and reconciliation rather than in-memory timers. SRS §10 supplies proposed targets: 99.5% monthly availability, API p95 <500 ms, successful call setup p95 ≤15 seconds, ≥99% crash-free app sessions, <5% failed attempts with stated exclusions, and a ≥100-concurrent-call trial plus a 1,000-call scaling/cost plan. See reconciliation for exact measurement limits. Region, pilot workload, RPO/RTO and retention remain open. No target has been achieved or tested.
