# 0003 — Managed RTC and billing evidence

Status: Proposed.

## Context

Paid audio cannot trust mobile timers or signaling-only join notifications.

## Decision

Select a managed provider after contract/network/privacy tests; normalize authenticated media-connected evidence and meter only two-party intervals. Evaluate LiveKit Cloud first, without final vendor commitment.

## Consequences

No homemade WebRTC, recording or transcription. Provider control/recovery semantics and unresolved grace/rounding policies block paid-path completion.

## SRS v1.0 amendment

C02 requires explicit approval of the 12-state call model versus SRS CLOSED/DISPUTED/ADJUSTED workflows. The earlier complete transition graph has been replaced by source-aligned live-state edges with post-call mapping pending. C01 failed-active-call charges remain unresolved; C03 retains exclusion of unconnected time.
