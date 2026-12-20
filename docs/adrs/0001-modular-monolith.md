# 0001 — Modular monolith

Status: Proposed.

## Context

A small team needs strict boundaries and strong local transactions without distributed-services overhead.

## Decision

Use Java 21/Spring Boot 3.5.x in one Maven artifact, module-local internals and public contracts, enforced with architecture tests.

## Consequences

No premature microservices. Cross-module atomic workflows use contracts in one DB transaction. A module split requires measured operational need and a new ADR.
