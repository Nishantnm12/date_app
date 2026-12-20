# Additional design details from SRS v1.0

All content is proposed architecture against the supplied SRS, not implemented features. [Reconciliation](SRS_RECONCILIATION.md) identifies unresolved conflicts; [traceability](SRS_TRACEABILITY.md) retains exact requirement IDs and priorities.

## Account, profile and public deletion flows

Adult confirmation precedes eligible account creation. Phone OTP challenge state may exist before the account; adult confirmation, OTP verification and three policy acceptances are separate gates. Server records account lifecycle transitions (pending verification, active, temporarily restricted, suspended, deletion requested, deleted/anonymised, closed) separately from customer/applicant/listener capabilities. Mapping the SRS's combined role/state labels is C09. No staff/client action can bypass suspension by granting another role.

Public deletion path: accessible web request → generic receipt → bounded ownership-verification challenge → verified account binding → same deletion orchestrator as in-app request → prompt capability/session revocation → hold/retention-aware erasure → status/confirmation. The public page and web client are later delivery work; backend contracts alone do not satisfy publication acceptance. Unknown accounts get indistinguishable responses. Verification and receipt tokens are distinct, short lived/scoped where appropriate, stored as digests, never logged in request URLs. No public path reveals account existence or deletes solely from a supplied phone number.

Customers choose pseudonymous names and an approved avatar catalog; no media upload. Listener public profiles include every FR-LIS-006 field, exposing only approved voice/profile content, public language/tag/style/rate and safe verification/training badges. Private KYC/contact/provider identifiers never appear. The four listening-style choices are SRS vocabulary, not invented scoring rules. Clinical or medical claims remain forbidden even in practical-discussion tags.

## Quote, budget and earnings views

A pre-call quote gives exact per-minute rate and disclosed billing basis, applicable displayed taxes/charges, expiry and policy versions. Calling requires quote acknowledgement and rechecks eligibility; it cannot silently change rate because of a delayed acceptance. Snapshot timing/expiry is a review item, with no retroactive active-call repricing permitted.

Reserve only authorized funds/limit; stop customer accrual at the durable budget fence and request provider force-end before exhaustion according to approved rounding/headroom. If provider controls or callbacks are late, extra provider usage is a platform exception, not negative customer balance. Funding extension requires a new explicit valid authorization; client timers cannot grant it. FR-PAY-006 stop is mandatory even though AT-006 mentions warning. Neutral warnings can precede the stop.

Payout terms show threshold, frequency, deductions and settlement cutoff before listener accepts calls; values await finance approval. Verify identity and tokenized bank/UPI destination through an approved provider. Terms change through immutable versions, with acknowledgements. An expired verification/hold or missing required acknowledgement makes new eligibility fail safely.

Earnings lifecycle is a projection over immutable amount/allocation events. PENDING becomes AVAILABLE under approved verification/settlement/dispute rules, AVAILABLE can reserve PAYOUT_REQUESTED, confirmed success becomes PAID, justified holds mark HELD allocations, and authorized reversal becomes REVERSED through new ledger journals. A partly held/paid earning can have amounts in several buckets; do not rewrite the original earning amount or model its entire balance as one enum. State movement must conserve original earning plus explicit adjustments and prevent double allocation.

## Referral and fraud review

Listener referral attribution binds one referrer and referred applicant. Approved identity, published quality/activity evidence and cap headroom are prerequisites to an award; installs/raw signup never qualify. Cap scope/values, milestone metrics, evidence windows and release/reversal policy require decisions. Rule versions make award calculations reproducible. One-level prevents commission on another referrer's referral tree. Manual review may be the first workflow; actual posting must still enforce idempotency, cap locks, verified milestone and audit. Customer referral credits are SHOULD and depend on a qualifying paid transaction plus the same legal credit gate.

Fraud signals operate on approved minimal metadata: repeated linked identity/device/payment patterns, self-referral, short reciprocal/circular sessions, fake-call/session anomalies and beneficiary mismatch. Flag and assign review; do not automatically treat shared-device users as proven fraud or define hidden thresholds here. Signals have rule/version/evidence references and allow reviewer reasons and appeal rules. Pause automatic reward release on qualifying unresolved flags; holds require documented terms and safety/finance due process. No call-content recording or automated diagnosis is introduced.

## Analytics event and metric dictionary

Event ingestion is allowlisted, versioned and idempotent. Server facts drive financial/call metrics. Future client/install signals are untrusted funnel telemetry and cannot confer earnings or payment success. Each metric has an owner, time zone, aggregation/window, denominator, exclusion list, source freshness and revision policy. Values remain missing/unsupported until their actual source is integrated; no fabricated installs or costs.

| Metric/event | Source and planned calculation | Definition still requiring sign-off |
|---|---|---|
| installs | Future approved store/acquisition/client first-open integration, deduplicated by approved pseudonymous attribution key | Installs vs first-open, reinstall handling, consent and measurement gaps |
| signup_completed / registrations | Server OTP + pre-account adult gate + policies accepted | Cohort time zone and registration-window boundaries |
| listener_application_submitted / approved | Application lifecycle committed events | Reapplication treatment |
| listener_available_minutes | Presence eligibility intervals, bounded by heartbeat TTL and durable restriction events | Treatment of network uncertainty and busy intervals |
| match_request / match_found | Idempotent request and successfully reserved candidate events | Timeout/cancel vs infrastructure-failure segmentation |
| call_requested / accepted / connected / ended | Session events with provider-confirmed connection, session ID and final reason | Attempt-level exclusions and late event handling |
| connection_success / technical_failure_rate | Successful two-party connections / eligible attempts with SRS exclusion categories separately reported | User-cancel/network-loss evidence and denominator; never silently drop failures |
| billable_minutes | Exact finalized connected duration plus approved rounding policy, journal-linked | Raw connected vs charged units reported separately; C01 failure policy |
| first_paid_call_conversion | Registered cohort with first eligible paid call in defined window / registered cohort | Conversion window not specified by SRS |
| 30_day_repeat_payer_rate | First-time payer cohort with second paid transaction within 30 days | Paid transaction vs paid call, refund/reversal and cohort-maturity treatment |
| listener_utilisation | SRS: billable listener minutes / available listener minutes | SRS defines available as eligible to receive calls, which can exclude busy time; clarify whether denominator includes occupied on-duty time before interpreting as occupancy % |
| payout_rate | Ledger-backed paid payout amount or successful payout count against chosen eligible baseline | SRS requires rate but does not define amount/count denominator, frequency or window |
| complaint/report/severe_report_rate | Category/severity reports per 1,000 sessions; distinguish unique reported sessions from report count | Duplicate-report and severity revision policy |
| refund_rate | Posted refund/adjustment amounts or affected charges/sessions against defined paid baseline | Count vs value view and time-of-charge vs refund cohort |
| contribution_per_paid_minute | Collections excluding applicable taxes less approved variable RTC/payment/payout/referral/refund/service costs, divided by paid minutes | Accounting recognition basis, fee/tax attribution, delayed invoices, zero-minute periods |
| source_attribution | Organic, customer referral, listener referral, campus ambassador, paid; creator also recorded per §14 | Attribution model/window, campaign/cohort dimensions, anti-spoofing and multi-touch conflict handling |

Backfill/recompute projection revisions from immutable source events without altering journals. Report disputed/late-adjusted periods transparently. Analytics aggregates cannot rewrite financial truth or allow finance staff to edit source call events. Suppress private/low-count breakdowns under an approved privacy policy. Campaign/cohort administration needs explicit permission and audit, not arbitrary event SQL.

## Safety operations and localization

Reports capture bounded free text, reporter/subject, optional verified session reference, reason/category, severity, server time and status; recordings are not accepted. Case queue includes SLA policy/due time, assignee, evidence metadata, event/action history and escalation path. Evidence access records actor/resource/time/reason even for reads. Published grievance/contact route yields a trackable complaint with private owner-scoped status. Statutory timelines/applicability need current counsel review; no timer is hardcoded from unverified source research.

Playbook routes: sexual solicitation to report/block and reviewed sanctions; threats/blackmail/doxxing to participant termination plus priority safety escalation/preserved metadata; off-platform contact/payment solicitation to visible prevention guidance and review; technical quality disputes to provider/billing evidence and authorized adjustments; acute crisis disclosure to approved nonclinical notice/resource protocol; suspected fake/referral fraud to paused automatic rewards and assigned review. No claim of live monitoring, diagnosis, emergency dispatch or guaranteed rescue.

Hindi and English localized versions are required for customer policies and critical safety/payment messages. Track policy kind/version/locale/content digest and publication, with no silent English fallback for critical undisclosed terms. Actual client readability, contrast, screen-reader primary actions, no colour-only errors and budget-device/4G/mic-denial testing remain future acceptance work. No Flutter, React, prototype or public deployment is authorized by these requirements.
