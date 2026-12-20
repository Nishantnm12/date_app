# 0002 — Authoritative state and delivery

Status: Proposed.

## Context

Redis leases can expire, processes can restart, and vendor callbacks can duplicate.

## Decision

Use PostgreSQL constraints/locks for participant ownership and money; Redis for presence/rate limits/coordination only; transactional inbox/outbox and durable deadlines.

## Consequences

At-least-once delivery requires idempotent effects and reconciliation. Some stale read projections are acceptable; stale admission/financial decisions are not.
