# Open decisions and approval register

No default values in this register are approved business rules. Owners and evidence must be assigned before each affected milestone. The separate SRS has been read in full and reconciled in [SRS_RECONCILIATION.md](SRS_RECONCILIATION.md). Proposed amendments and unresolved source conflicts still await approval.

| ID | Decision / owner to assign | Technical impact / blocking point |
|---|---|---|
| D01 | SRS receipt/full-content review COMPLETE; approve reconciled architecture and resolve C01–C10; product | Missing-source blocker closed; build approval received; foundation underway; affected business rules remain blocked by source conflicts |
| D02 | Written Play classification for the actual 1:1 service and each SKU; product/store counsel | FR-PAY-002 blocks implementing a selected payment model before classification; model-neutral ledger/ports may be designed and tested after architecture approval; no coins/collection bypass via sandbox |
| D03 | Indian funds flow, provider/regulatory responsibilities, PPI/PA treatment; legal/payments | Blocks live collection/stored value/transfers; provider authorization, escrow/split-settlement and ledger account policy |
| D04 | Customer age assurance and evidence; safety/legal | Adult-only invariant fixed; attestation vs provider assurance determines onboarding and privacy |
| D05 | Applicable privacy/data protection, grievance, consumer/refund and retention obligations; legal/privacy | Retention/legal holds, deletion/backup erasure, consent basis, DPA/subprocessors and cross-border/location policy; not a legal conclusion in this design |
| D06 | Listener engagement, tax/invoice/withholding/GST and principal-agent treatment; legal/finance | Revenue recognition, tax accounts, earnings, invoicing and payout reporting |
| D07 | RTC vendor/plan/region, SLA, Java/Flutter SDK, metadata retention and recording disablement; engineering/privacy | Blocks paid calling; verify media-connected evidence, force-end/rejoin, event recovery, India network quality |
| D08 | KYC/age vendor, verification refresh/expiry, manual review and appeals; safety/privacy | Listener activation checks, hosted data collection, callback contract |
| D09 | SMS and FCM projects/provider credentials, OTP risk limits and delivery fallback; security | Auth reliability, costs, abuse controls; dev adapters cannot ship |
| D10 | Funding model, authorization ceiling, extension/low-funds behavior, spending limits and unknown outcomes; finance/product | Billing termination watchdog, refunds, reservation saga, FR-PAY-006 no-negative balance and mandatory stop are fixed requirements; funding model must support them |
| D11 | Rates, billing unit/rounding/minimum duration, split/residual allocation, taxes and free/promotional eligibility; finance/product | Calculator policy versions and receipt schema; no unapproved free trials or coin conversion |
| D12 | Ring/setup deadlines, reconnect grace and disconnected-time charge policy, timestamp uncertainty cap and reconciliation window; product/engineering | Session guards/deadline workers and finalization rules. §2 excludes unconnected time; retain exclusion. C03 flags §7 inconsistency; grace/precision still open |
| D13 | Training content/required versions, passing score, retake policy, voice length/content review; safety/operations | Onboarding readiness gate; no invented pass score/attempt count |
| D14 | Intent/language/dialect vocabulary and qualification rules, Hinglish representation; product/safety | Catalog joins, eligibility and discovery; do not treat informal language labels as verified qualifications |
| D15 | Ranking weights/normalization, quality reliability sampling, repeat preference, fairness and cold start; product/data | Configured ranker and test fixtures; no payment/referral override of safety filters |
| D16 | Availability TTL/heartbeat, schedule overlap, device concurrency and clock tolerances; engineering/product | Presence grace and reservation freshness, database admission protocol |
| D17 | Report categories/severity, unblock eligibility, active-call behavior on block, warning/restriction durations and ban appeals; safety/legal | Moderation state machine; future matches always blocked immediately |
| D18 | Escalation severity/SLA/playbook and nonclinical crisis wording; safety/operations | Assigned escalation queues, on-call, no emergency-service promises |
| D19 | Payout thresholds/cadence, dispute windows, justified holds, negative earnings/clawbacks and failed transfers; finance/legal/safety | Eligibility engine, hold precedence and accounting adjustments |
| D20 | Refund/dispute entitlement, partial refunds, post-payout losses and provider fees; finance/legal | Refund allocations and adjustment rules, prevents arbitrary balance edits |
| D21 | Referral incentive, qualifying events, anti-fraud, caps and review; product/finance/safety | SRS fixes one-level/capped listener rewards after verified onboarding + quality/activity milestone; cap values, milestone, pricing and fraud rules still open. No raw install/signup reward |
| D22 | Staff permission assignments, MFA method/recovery, break-glass bootstrap, maker/checker finance workflow; security/operations | Privileged identity, grants, separation of duties, no self-elevation |
| D23 | Region/hosting, expected peak sessions/users, SLO/p95, RPO/RTO, backup/restore, on-call and budgets; operations/product | SRS §10 proposed targets now recorded; pilot workload/region/RPO/RTO still open; ≥100-call provider trial and 1,000-call cost plan required |
| D24 | Profile fields, aliases, public feedback display, voice-intro consent and asset retention; product/privacy | Minimized profile DTO and moderation; public phone exposure remains forbidden |
| D25 | Account deletion timing, active calls/unsettled funds and legal holds; privacy/finance | Prompt capability revocation, erasure orchestration and retained immutable anchors |
| D26 | Owned reverse-DNS namespace and supported patch/dependency policy; engineering | Maven coordinates, signing/releases, Java/Spring patch maintenance |

Review stages: (1) full SRS reviewed and proposed reconciliation delivered; (2) approve this architecture and explicitly authorize foundation work; (3) approve policy/vendor decisions before affected module activation; (4) obtain separately documented legal/store/payment approval before live financial flows; (5) production readiness review backed by tests and restore/vendor drills. None is inferred from elapsed time or a development test passing.

## Additional source conflicts

C01–C10 are recorded with source clauses and proposed treatment in [reconciliation](SRS_RECONCILIATION.md#conflicts-and-interpretations-requiring-approval). C01 failed-active-call charging and C02 lifecycle/closure mapping must be resolved before their domain logic/migrations. No assumption is authorized by the presence of a proposed diagram. SRS recommended weekly/fortnightly payouts are not an approved cadence. Public web deletion, beneficiary verification, explicit analytics and mandatory capped listener-referral rules are no longer optional design omissions.
