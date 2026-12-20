# SRS v1.0 reconciliation

Status at review: full content review complete; architecture amendments proposed. **Subsequent user message authorized the build; M1 foundation is now implemented and verified locally.** This report preserves unresolved source interpretations; see [BUILD_STATUS.md](BUILD_STATUS.md). Review date: 20 December 2026.

## Source and authority

Read all 18 sections, 24 tables, document control, all research references and header/footer text of the supplied Word document. The OOXML has 737 paragraphs, no images, tracked insertions or tracked deletions. This was a content review, not a visual layout review. Original Word file remains unchanged.

Source: `/home/shivam/Downloads/Conversation_Marketplace_SRS_v1.0 (2).docx`. Document version/date: 1.0 / 12 December 2026. SHA-256: `1653d1e1b6cb3c2264b3d9494aff12f5411b6d676ba93717c548154a49cddeb9`. [Extracted text](requirements/SRS_v1.0_EXTRACTED.txt) preserves paragraphs and table-row text in body order for review; it is not a replacement for Word layout.

The user's request sets workflow and technology constraints. The SRS supplies primary functional requirements and priorities; its suggested stack, prototype plan and future video suggestions are document content, not new instructions to start development or change scope. Keep Java 21/Spring Boot 3.5.x/Maven and all 24 modules from the user brief. No frontend or prototype is authorized. Requirements marked SHOULD remain visible and are not silently upgraded to MUST; the user's stronger explicit requirements still apply.

Found **72 functional IDs: 64 MUST and 8 SHOULD**, plus 12 business rules and 15 acceptance scenarios. All are mapped in [SRS traceability](SRS_TRACEABILITY.md). The previous 148 brief rows remain supplemental. No IDs indicate implemented or passing functionality.

## Material changes from the provisional design

| SRS source | Reconciled design change | Evidence needed before completion |
|---|---|---|
| FR-ACC-002, BR-001 | Neutral adult gate occurs before account creation; limited OTP proof may exist without an eligible account. Include applicable Play minor-access configuration in release checks. | AdultGateIT plus eventual Play/device review, not backend-only proof |
| FR-ACC-005, AT-014 | Add public web deletion request path alongside authenticated in-app initiation; web flow proves ownership and avoids account enumeration. | PublicDeletionIT, retention/hold disclosure and eventual published web page |
| FR-CUS-001–004 | Pseudonymous alias, catalog avatar choice, mandatory intent and approved language/style selections. Seed the four specified styles: listen without advice; reflective questions; practical discussion; light/casual. | DTO/validation/catalog tests; customer media uploads remain forbidden |
| FR-LIS-006, FR-PAY-001 | Safe profile includes verification/training badges, voice intro, availability and visible rate. Add immutable pre-call quote/disclosure of per-minute rate, taxes/charges and billing basis. | ProfileContractIT, QuoteDisclosureIT and future UI review |
| FR-CAL-005, FR-PAY-006 | Session view includes authoritative billable timing, rate and approved balance or remaining spending limit. Mandatory server stop fence at disclosed limit; never negative customer balance. | BudgetStopIT including delayed callback/control failure; warnings alone do not satisfy FR-PAY-006 |
| FR-PAY-008 | Usage credits, if approved, cannot transfer between users or cash out. Listener payable/payout is separate from customer credit. | CreditBoundaryIT, no transfer/cashout API/account authorization |
| FR-EAR-002–004 | Explicit earnings lifecycle, verified payout identity/bank/UPI destination, and versioned threshold/frequency/deduction/cutoff terms disclosed before listener accepts calls. | EarningsLifecycleIT, BeneficiaryVerificationIT, PayoutTermsIT |
| FR-EAR-005 | Fraud flags for fake calls, self-referrals, duplicate accounts, circular transactions, abnormal sessions and payout mismatch. Metadata only, no audio surveillance. | FraudSignalIT using defined fixtures and human-review queue |
| FR-REF-001–003, BR-007–008 | Unique listener referrer/applicant pair; verified onboarding plus published quality/activity milestone; one level only, capped and audited; no reward on install/signup/self-referral. | ReferralMilestoneIT, cap contention and duplicate-identity/device review |
| FR-SAF-003,006,009 | Explicit report description, severity/SLA queue, evidence-access logs, approved nonclinical escalation playbook and verified India resources before launch. | ReportSchemaIT, CaseSlaIT, playbook/resource approval; no resource list invented in this review |
| FR-ANA-001–002, §§14,18 | Define all required funnel, finance, quality, utilisation and attribution metrics, including campus ambassador sources and creator attribution from §14. | AnalyticsDefinitionIT with reproducible cohorts, window definitions and finance joins |
| FR-SUP-001, §12.3 | Public support/grievance contact and tracked complaint workflow; legal applicability determines deadlines. | GrievanceWorkflowIT and publication/operational staffing review |
| §10 | Carry stated quantitative proposed launch targets into capacity/reliability plan rather than marking every target unknown. | Measured load/device/vendor evidence; targets are not achieved results |
| §§10,18 | Hindi and English policy/safety/payment content; no contacts/location permission by default; accessibility and budget Android/unstable 4G tests. | Backend localization/schema checks plus later client/device/accessibility evidence |
| §§16,18 | All MUSTs and published policies, staffed operations, signed reviews and 100-call trial are launch gates. SHOULD features can phase; core listener referral requirements cannot all be moved to Pilot 1.1. | Launch evidence checklist, not only backend green CI |

## Conflicts and interpretations requiring approval

| ID | Exact issue | Proposed treatment; approval remains required |
|---|---|---|
| C01 | FR-PAY-007 says failed or unconnected calls shall not create a charge; §7 permits verified active-time charge for failed outcomes. AT-004 also says RTC connection failure yields zero. | Unconnected is always zero. For a failure after ACTIVE, choose explicit zero/refund policy or amend FR-PAY-007 to permit verified connected-time charges. No calculator or launch rule is approved for that case. Earlier provisional partial-charge prose is withdrawn. |
| C02 | Brief lists 12 call states; §7 adds CLOSED, DISPUTED and ADJUSTED. §7 sends FAILED/CANCELLED/EXPIRED to CLOSED, while the draft routed all through SETTLED. | Proposed model: 12 call states plus separate closure/dispute/adjustment workflows; keep original outcome and durable zero-settlement fact. This is a proposal, not a silently accepted equivalence. Approve mapping before state-machine implementation. |
| C03 | §2 excludes unconnected time; §7 conditionally allows disconnected-time charges if disclosed/justified. | Preserve no charge for unconnected time as the stricter invariant. Grace duration and timestamp uncertainty still need policy. Any disconnected-time charge needs formal SRS amendment/review, not a configurable hidden override. |
| C04 | FR-CAL-001 says token for each request; §7 creates room/token at ACCEPTED. | Allocate unique session/request ID first; mint usable short-lived participant grants only after acceptance. Confirm wording; never let an unaccepted request join media. |
| C05 | FR-PAY-002 and §12 require classification before payment-model implementation; prior brief only expressly barred production wallet/collection. | Design ports and a model-neutral ledger can proceed after architecture approval. Do not implement a selected commercial payment flow before written classification. Sandbox evidence for a selected funds flow needs this gate too; a test flag is not a bypass. |
| C06 | §16 places referral milestone automation in Pilot 1.1, but FR-REF-002/003 are MVP MUSTs. | Manual review is acceptable initially if server enforces eligibility, caps, uniqueness and audit before every award. Unsafe unrestricted referral rewards cannot launch; optional automation may phase. |
| C07 | SRS §3 says administrator manages roles; brief prohibits self-elevation and defines SUPER_ADMIN. | Retain explicit RBAC grant permission under controlled super-admin policy; no self-grants, implicit finance permissions or editable audit history. Confirm who receives grant permission. |
| C08 | §§3,4 mention favourite/rebook/schedule; FR-MAT-006 is SHOULD and §16 phases to Pilot 1.1. | Retain planned contracts and phase scheduling/rebooking; do not claim them as MVP MUSTs unless founder changes priority. |
| C09 | SRS account labels combine capability and lifecycle (active customer/listener) while users may hold multiple roles. | Separate account lifecycle, scoped restrictions and roles/capabilities; expose combined display state. Never represent a suspended account as eligible because one role remains active. Review transition mapping before migration. |
| C10 | FR-PAY-006 mandates stop at limit; AT-006 permits warning or ending under published rule. | Enforce stop/no-negative invariant; warning precedes stop and cannot replace it. Provider kill latency/rounding exposure is platform risk, never negative customer credit. |

## Non-functional baseline from §10

These are the SRS's **proposed targets**, subject to documented revision after RTC selection and controlled tests, not silent removal:

| Target | Verification boundary |
|---|---|
| 99.5% monthly service availability, excluding declared maintenance/upstream outages | API and calling separately; also report raw availability and exclusion reasons |
| API p95 below 500 ms at agreed pilot load, excluding third-party calls | Load harness with request mix, data size, machine size and dependency latency recorded |
| Successful call connection p95 within 15 seconds on supported networks | Actual provider plus client/device evidence; backend mock cannot establish this |
| Crash-free app sessions ≥99%; failed call attempts below 5% with defined exclusions | Future client instrumentation and call funnel denominator; cannot finish in backend-only phase |
| At least 100 simultaneous 1:1 calls; documented path/cost to 1,000 | 200 concurrent participant media connections for the 100-call trial, with real vendor quotas/costs |
| TLS/encryption, MFA, least privilege, signed callbacks, secret/dependency scanning | Security integration tests and operational evidence |
| No recording/transcription or contacts/location permission by default; private phones | Provider control tests, schema/serialization tests and eventual Android manifest/runtime checks |
| Reconstructable financial/session/KYC/moderation/admin evidence | Audit reconstruction drill, preserving minimal metadata and legal retention rules |
| Budget Android, constrained memory, unstable 4G and missing mic/network | Later real-device tests, not new frontend authorization |
| Hindi and English; accessible critical policies/safety/payments | Versioned localized content plus later readable/screen-reader/no-colour-only UI review |

## Research claims and publication gates

The SRS's legal commencement dates, regulatory descriptions and competitor facts remain source-document claims, not fresh legal conclusions from this reconciliation. Counsel must verify current primary sources and applicability before launch; no legal timetable is newly asserted here. Prior reference-listing observation of a Teen rating differs from SRS R2's adult-only characterization. Our explicit 18+ scope controls; do not rely on competitor age targeting as proof of policy compliance.

Policies to publish/version before public launch: Privacy Notice, Terms, Community Guidelines, listener agreement, payout terms, cancellation/refund policy and public account-deletion page. Assign KYC, training, safety escalation, fraud review, reconciliation and support ownership. A backend-only completion report cannot declare mobile/admin UX, Play settings, device tests, moderation staffing or public-launch readiness complete.

## Approval boundary

SRS receipt closes the missing-source gap. C01–C10 remain review items; architecture is not approved by the act of attaching the SRS. The user subsequently authorized the build. Foundation work is separate from unresolved billing policy/vendor/legal decisions. The reconciliation itself created no application code; current implementation is recorded in BUILD_STATUS.md. No Flutter/React work has begun.
