# Call lifecycle and billing architecture

## Invariants and authority

Exactly one customer and one approved listener per session; no self-call. Every call has an opaque UUID and one current RTC room epoch. Only the assigned listener may accept/decline an unexpired ringing invitation. A user cannot hold two nonterminal participant reservations, including across customer/listener roles. PostgreSQL uniqueness and locked commands enforce this even if Redis is lost or two application replicas race.

No client timer, app join notification, push delivery, listener acceptance or room creation starts billing. Only authenticated provider evidence that **both authorized participants have established media connectivity** can do so. The RTC adapter normalizes provider connection identifiers, timestamps and media state; a vendor without sufficient evidence cannot be selected for paid launch.

## State graph after SRS review

The 12 call states from the user brief remain the proposed call aggregate. SRS §7 additionally names CLOSED, DISPUTED and ADJUSTED. **C02 is unresolved**: the proposal places closure/dispute/adjustment in separate workflows while preserving call outcome and financial facts. This mapping is not approved. No complete transition whitelist may be implemented until it is reconciled.

The live-state edges below match §7; note REQUESTED→EXPIRED and ACCEPTED/CONNECTING→EXPIRED from the earlier draft have been removed. Setup deadline failure uses FAILED under §7 unless the SRS is amended.

```mermaid
stateDiagram-v2
  [*] --> REQUESTED
  REQUESTED --> RINGING
  REQUESTED --> CANCELLED
  REQUESTED --> FAILED
  RINGING --> ACCEPTED
  RINGING --> CANCELLED
  RINGING --> EXPIRED
  RINGING --> FAILED
  ACCEPTED --> CONNECTING
  ACCEPTED --> FAILED
  ACCEPTED --> CANCELLED
  CONNECTING --> ACTIVE
  CONNECTING --> FAILED
  CONNECTING --> CANCELLED
  ACTIVE --> RECONNECTING
  ACTIVE --> COMPLETED
  ACTIVE --> FAILED
  RECONNECTING --> ACTIVE
  RECONNECTING --> COMPLETED
  RECONNECTING --> FAILED
  COMPLETED --> SETTLED
```

SRS §7 routes FAILED/CANCELLED/EXPIRED to CLOSED and SETTLED to DISPUTED/ADJUSTED/CLOSED. Those post-call edges are deliberately withheld from this partial graph pending C02. Final outcome, closure, dispute and monetary adjustment must remain reconstructable, with no return to a live session. Zero-charge finalization creates an immutable settlement fact without positive journal lines.

**C01 blocks failed-active-call charging:** FR-PAY-007 says failed calls shall not create a customer charge, while §7 allows verified active-time charge after failure. The earlier proposal allowing such charges is withdrawn pending explicit source reconciliation. Unconnected/setup/ringing time is always zero. No failure-path charge is approved by this document.

## Command and race protocol

1. Match/browse supplies a candidate, not a reservation. In a short transaction lock both user/eligibility rows in ascending UUID order, then relevant session/participant rows. Recheck account/adult/consent/approval, qualifications, effective availability, bilateral block, restriction, rate version and funding eligibility. Insert both `active_participants` rows with session/epoch, snapshot policies and persist REQUESTED+event/outbox. PK(user_id) rejects a second reservation. Funding reservation/authorization must already be valid or use the provider saga described below; no external call occurs under the lock.
2. A durable worker transitions REQUESTED→RINGING and sends invitation through outbox. FCM may be duplicated or lost; listener polls/resyncs. Ring timeout uses database deadline, never only an in-memory timer.
3. Acceptance requires assigned listener, expected session version/epoch, unexpired deadline and current eligibility under the same lock order. First valid command advances to ACCEPTED; duplicate, stale and losing commands get 409. Decline uses CANCELLED+reason, not an invented extra state. A racing timeout competes under the same row lock.
4. Worker provisions a unique room with vendor idempotency or lookup-by-session reconciliation, records room epoch, advances to CONNECTING and permits short-lived participant-specific tokens. Never expose a third participant, recording, transcription, video, screen-share or chat/data capability. Backend kicks unauthorized/unexpected participants and flags the incident.
5. Verified provider events enter durable inbox. An ordered aggregate processor checks room/connection epoch and reconstitutes both parties' connection intervals. Two-party connected evidence opens ACTIVE and a billable interval; stale-room events cannot activate a new call. Repeated/reordered joins/leaves do not create overlapping intervals.
6. Disconnect closes the current connected interval and enters RECONNECTING; explicit participant termination ends promptly instead of waiting for grace. SRS §2 excludes unconnected time; no billing during disconnected/reconnect periods is retained. C03 flags §7 inconsistency; grace duration and timestamp handling still need approval, with no hardcoded default. Rejoin within grace opens a new interval only after trusted two-party confirmation. Deadline expiry ends with FAILED+reason. Last known connected events are not permission for unlimited billing.
7. Either participant end, safety command or watchdog terminates the durable session. Record a stop fence immediately, enqueue provider remove/close, deny further token issuance, freeze additional billable time and confirm room closure via retry/query. Existing RTC tokens may remain usable unless provider controls revoke them; test this explicitly. Release participant rows only after provider termination is confirmed, or quarantine eligibility until reconciled, to prevent overlap with a lingering old room. Release is conditional on matching session/epoch, so stale cleanup cannot free a new call.
8. Subject to resolved C01/C02 outcome rules, earnings worker finalizes evidence and posts exactly one session settlement. It records acknowledgement through a calling contract; `SETTLED` means settlement recorded, not that money has reached a listener's bank. Provider collection/payout statuses are independent.

Blocks and restrictions linearize through the same participant eligibility locks. Block commits immediately prevent future reservation/acceptance; whether block ends an existing call automatically is unresolved. User termination remains available regardless of billing status. Safety suspensions revoke future capabilities immediately and trigger provider force-end when approved scope requires it.

## Trusted timeline and billing calculation

Store provider occurrence time, server receive time, source event ID, room/participant connection epoch and timestamp precision. Do not use receive order as connection order. Connection intervals are the intersections of the two authenticated participant connection timelines, clipped to accepted session/room epoch and server termination fences. Billing begins no earlier than both media connections exist. Delayed evidence must not regress terminal state.

`billable_ms = sum(end_ms - start_ms)` over validated, nonoverlapping two-party intervals, excluding ringing/setup/disconnect time. Exact rounding unit, minimum duration, taxes, rate split and reconnect policy are open decisions. Arithmetic uses checked integer operations/BigInteger intermediates and integer paise results. A versioned billing calculator applies the approved rounding policy **once at its approved boundary**, not an independent per-client or per-webhook rounding. Store exact billable duration and rate/split/tax/policy versions for reproduction. No price change can alter an in-progress call's snapshot.

A settlement evidence digest links the finalized metadata, policy snapshot and calculation. If timestamps conflict, provider precision is insufficient, evidence is missing or a leave is delayed, mark pending reconciliation; do not infer chargeable duration from client timers or uninterrupted last-known presence. A bounded close/reconciliation window and conservative cap need approval. After a posted settlement, late valid evidence produces reviewed immutable adjustment/reversal, never edits to past ledger entries.

## Funding model boundary

FR-PAY-002 bars implementing a selected commercial payment model before signed classification/funds-flow review; production coins/collection remain barred. Model-neutral core/ports require architecture approval first. Calling depends on a `FundingAuthorization` port (`authorize`, `reserve`, `release`, `capture`, `reconcile`) rather than wallet-specific entities. Candidate models: provider-authorized bounded per-call capture, prepaid session purchase, or approved usage balance. Each has different consumer/store/legal consequences and remains unselected.

External authorization is a saga: create pending funding intent → authorize with stable provider key outside DB transaction → persist verified result → reserve call eligibility → compensate/release if reservation fails. A selected model must support FR-PAY-006: mandatory stop at the disclosed threshold and no negative customer balance. Reserve a bounded customer budget atomically and stop accrual at its authorized fence even if provider termination is delayed; excess provider time/cost is not charged beyond customer authorization. Conservative rounding/headroom and termination latency must be validated before selecting the model; no credit-risk policy may silently waive this requirement. Extension/remaining-budget disclosure and missing evidence still need approved rules. Never allow two sessions to reserve the same available balance through independent reads; approved stored value would require locked ledger-backed reservations.

## Recovery and tests

Process restarts reload deadlines, active participants and pending provider work from PostgreSQL. Redis flush must not allow a second call. Provider outage blocks new admissions and routes active sessions into bounded reconciliation. Reconcile durable sessions against provider room/participant snapshots; do not release reservations solely because a cache TTL expired.

Required tests: exhaustive allowed/forbidden transitions; duplicate/stale acceptance; parallel acceptance vs timeout/cancel/suspend; two customers claiming one listener; same user in two roles; lost Redis lease; stale cleanup epoch; delayed/duplicate/out-of-order webhook; unrecognized third participant; no charge with only one media-connected party; multiple reconnect intervals; end while webhook delayed; process kill during provisioning/settlement; old-token rejoin after closure; evidence gap/late adjustment; retry after crash without duplicate charge or earnings. Use real PostgreSQL/Redis plus managed-vendor sandbox contract tests before paid launch.

## SRS disclosure and token contracts

Before a call request, return an immutable quote ID/version with exact paise-per-minute rate, applicable disclosed taxes/charges, rounding basis, disconnect policy, funding ceiling and quote expiry. Reject a stale quote rather than silently accept a different rate. Session reads expose server billable duration/as-of time, rate snapshot and authorized remaining balance/limit; client estimates are display-only. Listener acceptance also requires current payout-terms disclosure from FR-EAR-004, not permission to change a financial value.

For C04 the proposed safe interpretation allocates request/session ID at REQUESTED and creates usable participant RTC grants only after ACCEPTED. A session heartbeat can supply client liveness/reconnect hints and display sync, never billable proof. No heartbeat may extend billing past authorized budget or replace provider evidence.
