# Financial ledger architecture

## Scope and launch gate

The ledger can be implemented/tested independently of a commercial payment model. Implementing a selected commercial payment model requires prior written Play classification and Indian funds-flow/payment review (FR-PAY-002). Production collection, spendable credits/coins and provider transfers remain disabled until those gates and operational approvals pass. No assumption that a marketplace balance is a legally exempt closed-system wallet. See [Google Play guidance](https://support.google.com/googleplay/android-developer/answer/10281818?hl=en) and [RBI directions](https://rbi.org.in/SCRIPTS/BS_ViewMasDirections.aspx?id=12896); only the required review can approve the actual product/funds flow.

## Accounting model

Account types: assets (bank, provider clearing, approved receivables), liabilities (listener payable, payout in transit, customer unearned funds only if approved, refunds payable), income (platform revenue) and expenses/contra-revenue as determined by accountant-approved policy. Each account has currency, normal side and optional owner; no cross-currency journal. Balance is derived from entries, with a locked rebuildable projection for operational reads. Customer display balance, if approved, is a liability projection, not an editable user column.

A journal is a single immutable business posting with at least two positive-value lines and equal debit and credit totals in integer paise. Zero-charge settlements are immutable settlement facts without a journal; **no zero-value pseudo-lines**. Accordingly the settlement-to-journal relation is optional for zero settlements. A full reversal posts opposing lines linked to the original journal. Partial refund/adjustments use their own business IDs, reason and authorization, with cumulative bounds and correct accounting treatment. Original facts never change.

Symbolic examples below explain conservation; they do not choose funds flow, principal/agent revenue recognition, fees or tax treatment. Assume approved flow and accountant sign-off, `C = L + P + T`, where C is charge, L listener payable, P platform revenue and T applicable tax liability. Tax payer/tax base and withholding treatment remain open; do not assume all tax is platform sales tax.

| Event | Debit | Credit | Comment |
|---|---|---|---|
| Approved customer prefunding (only if allowed) | Provider clearing C | Customer unearned funds C | No platform revenue on prefund |
| Usage against approved prefund | Customer unearned funds C | Listener payable L, platform revenue P, tax payable T | Exact allocation and rounding must conserve C |
| Authorized pay-per-call capture | Provider clearing C | Listener payable L, platform revenue P, tax payable T | Illustrative alternative, not chosen model |
| Provider remits funds | Bank net N + provider fee expense F | Provider clearing N+F | Fees independently reconciled |
| Reserve listener payout | Listener payable X | Payout in transit X | Removes spendable eligibility before external request |
| Payout succeeds | Payout in transit X | Bank/provider payout clearing X | Posting at confirmed terminal success |
| Payout definitively fails | Payout in transit X | Listener payable X | Restore eligibility only after failure is known |
| Full call reversal | Opposite entries of original charge journal | Opposite entries of original charge journal | Reversal and actual refund disbursement are separate events |

Payment-transaction lifecycle, funding authorization, call settlement, refund workflow and payout workflow are mutable state projections with immutable event histories; ledger monetary facts are immutable. A payment callback is not permission to insert arbitrary amounts: verify provider reference, approved amount/currency, legal state and source of truth before posting.

## Posting and concurrency protocol

Validate business authority/idempotency and compute the complete journal before the transaction. Lock involved spendable account/allocation rows in deterministic ID order; validate currency, positive integers, limits, funding reservations and balance where required. Insert unique business/idempotency record, journal and all lines, enforce deferred balance/closed-journal constraints, update projections and append outbox+audit in the same transaction. Commit all or none. Catch uniqueness conflicts and return the committed result rather than retrying monetary effects with a new key.

Database app role cannot update/delete posted journals/entries, cannot append lines after posting and cannot bypass the posting path. A row CHECK cannot enforce multirow balance; use deferred constraint validation or a narrowly privileged posting function and test direct SQL misuse under the application role. Migration/break-glass privileges are separately restricted and audited. Statement history and account balances are reconcilable from journal lines; immutable fact tables do not cascade delete on account removal.

Idempotency scopes: provider/project/event ID plus payment reference/transition, `session:{id}:settlement`, `refund:{requestId}`, `payout:{id}:attempt:{stableAttemptId}` and callback semantic outcome. Semantic business uniqueness is durable even if HTTP response caches expire. Same key with different amount/body is conflict and investigation, never a second posting.

## Session settlement and earnings

Calling supplies finalized outcome, trusted interval evidence and immutable pricing policy. Settlement locks session-settlement business key and participating accounts; calculates exact charge, allocation and rounding with overflow checks; posts one balanced charge journal (or zero settlement record); creates immutable listener earnings referencing settlement/journal; commits all with outbox. Calling's SETTLED acknowledgement can be retried without reposting. A failed payment capture remains a separate recoverable collection state; eligibility and exposure policy must be approved before selecting a model that permits this.

No floating-point amount, client-calculated duration or client-reported payment success is accepted. Split residual paise use a specified deterministic allocation rule, not silent truncation. Earnings availability can depend on dispute windows, holds, settlement and reconciliation; these are policy decisions, not assumed fixed durations.

## Refunds, payouts and reconciliation

Refund request validates cumulative refundable amount against locked original payment/charge allocations and existing pending refunds. Review/execution permissions are separate. Record pending operation/outbox with stable provider key; request refund outside DB transaction; confirm via signed callback/provider lookup; post required reversal/disbursement journals once. Transport timeout stays UNKNOWN/PENDING until reconciliation. Refunding a payment and reversing listener earnings require explicit allocation policy, especially after payout.

Payout request locks listener payable/available allocations and effective safety/finance holds. Reserve funds before creating any transfer; concurrent requests cannot overallocate an earning. A safety hold and payout approval synchronize under the same eligibility/account locks. A transfer already dispatched cannot be promised cancellable; record the hold, attempt vendor cancellation if supported and escalate. Retry the same provider operation after uncertain timeout; a new attempt is permitted only after the earlier one is definitively failed and reservations are consistent. Payout callbacks cannot undo a confirmed success or restore funds twice.

Scheduled reconciliation compares provider payment/refund/payout reports and clearing/bank statements with internal references, amounts, currencies, statuses and journal totals. Exceptions create assigned reconciliation items, evidence and auditable adjustments. Missing callbacks are recovered by provider lookup; unexpected external transactions are quarantined, not auto-attributed. Reconciliation completeness, zero imbalances, payout liabilities and outstanding clearing totals form finance reports. Approval cadence, report format and close procedures require finance sign-off.

## Financial test criteria

Property tests for balanced posting, allocation conservation, rounding and bounded integer arithmetic; PostgreSQL tests for direct forbidden updates, unbalanced insert rejection, append-after-posting rejection, concurrent balance reservation, duplicate settlement after crash, webhook duplicates across IDs, partial refunds racing full refunds, payout holds racing dispatch, timeout then late success, negative available balances, reversal uniqueness, projection rebuild and reconciliation discrepancies. Separate sandbox contract tests verify provider idempotency, signatures, lookup semantics and unknown outcomes. Tests use no real customer funds.

## SRS v1.0 additions and corrections

FR-PAY-002 is stronger than a production-enable toggle: do not implement a selected commercial payment model before written classification. Model-neutral ledger accounting/ports remain designable and testable after architecture approval. Customer credits, if approved, are non-transferable and non-withdrawable (FR-PAY-008); no transfer/cashout endpoint or account posting authority is offered. Listener earnings/payout liabilities are distinct and do not permit customer cash redemption.

FR-PAY-006 requires stop at the disclosed balance/limit and no negative customer balance. Locked funding reservations and an authoritative budget fence bound the final charge; provider kill delay cannot debit the customer beyond authorization. No approved risk setting may waive this. C01 in reconciliation blocks the final rule for a previously active call ending FAILED; the earlier assumption that partial failure charges are allowed is withdrawn. Every fully unconnected call has zero customer charge and earnings.

Earnings must expose PENDING, AVAILABLE, PAYOUT_REQUESTED, PAID, HELD and REVERSED as event-backed lifecycle/allocation projections, preserving immutable earned amounts. Partial payout/hold/reversal is represented by allocation amounts, not a single enum that falsely assigns the whole earning to one state. Payout identity and bank/UPI beneficiary verification plus applicable tax checks precede eligibility. Versioned payout threshold/frequency/deductions/cutoff terms are disclosed before listener acceptance, with acknowledgement evidence.

Listener referral awards require one unique referrer/referred applicant, verified onboarding and the published quality/activity milestone; cap and one-level-only rules apply atomically. Raw installs/signup, self-referral and unverified identities never generate payable awards. Cap values/milestones remain decisions. Store fraud flags and review identity/device/payment/session metadata for fake/circular calls, multi-account patterns and payout mismatches, with purpose/retention controls and no audio capture. A manual first-release review may satisfy eligibility review only when server constraints still prevent duplicate/ineligible/over-cap awards.
