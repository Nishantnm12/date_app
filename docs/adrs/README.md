# Architecture decision records

All records are **proposed**, awaiting architecture approval; no implementation is implied.

| ADR | Decision |
|---|---|
| [0001](0001-modular-monolith.md) | Single deployable with enforced domain contracts |
| [0002](0002-authoritative-state.md) | PostgreSQL authority; Redis ephemeral; durable inbox/outbox |
| [0003](0003-call-evidence.md) | Managed audio RTC and server-authoritative connection evidence |
| [0004](0004-financial-core.md) | Immutable ledger and fail-closed production payment gate |
| [0005](0005-privacy-and-safety.md) | No conversation recording/transcription; minimal identity storage |
