# 0004 — Immutable finance and payment gate

Status: Proposed.

## Context

Financial correctness must survive retries while the permitted commercial funds flow remains unresolved.

## Decision

Use integer paise, immutable balanced journals, durable business keys and reversals; isolate funding/collection/transfer adapters; deny live collection and stored value without written store/legal review.

## Consequences

Ledger can be tested without wallet launch. Accounting/tax/split/refund policy requires finance sign-off. Zero settlements have no positive-value journal.

## SRS v1.0 amendment

FR-PAY-002 requires written classification before selected payment-model implementation, not merely before production enablement. Model-neutral ledger/port work is distinct and still requires architecture approval. Failed-active-call charging is unresolved C01; no partial-failure charge policy is approved. Customer credits cannot transfer or cash out, and no-negative balance plus mandatory stop is fixed.
