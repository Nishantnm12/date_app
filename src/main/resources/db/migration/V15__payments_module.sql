-- Model-neutral payments port, durable funding reservations, spending fences, inbox dedup, and fail-closed compliance gate.
CREATE TABLE platform.compliance_approvals (
    id uuid PRIMARY KEY,
    scope varchar(64) NOT NULL,
    version varchar(32) NOT NULL,
    evidence_ref varchar(255) NOT NULL,
    approved_by uuid REFERENCES platform.users(id),
    effective_at timestamptz NOT NULL,
    expires_at timestamptz,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (scope, version)
);

CREATE TABLE platform.payment_transactions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    provider varchar(64) NOT NULL,
    provider_payment_ref varchar(160) UNIQUE,
    amount_paise bigint NOT NULL CHECK (amount_paise > 0),
    currency varchar(8) NOT NULL CHECK (currency = 'INR'),
    state varchar(32) NOT NULL CHECK (state IN ('INITIATED', 'AUTHORIZED', 'CAPTURED', 'FAILED', 'CANCELLED', 'REFUNDED')),
    idempotency_key varchar(160) NOT NULL,
    request_digest varchar(128) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (user_id, idempotency_key)
);

CREATE INDEX idx_payment_transactions_user ON platform.payment_transactions (user_id, created_at DESC);

CREATE TABLE platform.payment_events (
    id uuid PRIMARY KEY,
    payment_id uuid NOT NULL REFERENCES platform.payment_transactions(id),
    provider varchar(64) NOT NULL,
    provider_event_id varchar(160) NOT NULL,
    payload_digest varchar(128) NOT NULL,
    event_type varchar(64) NOT NULL,
    occurred_at timestamptz NOT NULL,
    UNIQUE (provider, provider_event_id)
);

CREATE TABLE platform.funding_reservations (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL UNIQUE,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    authorization_ref varchar(160) NOT NULL,
    ceiling_paise bigint NOT NULL CHECK (ceiling_paise >= 0),
    consumed_paise bigint NOT NULL DEFAULT 0 CHECK (consumed_paise >= 0),
    released_paise bigint NOT NULL DEFAULT 0 CHECK (released_paise >= 0),
    state varchar(32) NOT NULL CHECK (state IN ('RESERVED', 'CONSUMED', 'RELEASED', 'EXPIRED')),
    expires_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    CHECK (consumed_paise + released_paise <= ceiling_paise)
);

CREATE TABLE platform.spending_fences (
    session_id uuid PRIMARY KEY,
    stop_at timestamptz,
    maximum_charge_paise bigint NOT NULL CHECK (maximum_charge_paise >= 0),
    policy_version varchar(32) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.inbox_events (
    id uuid PRIMARY KEY,
    provider varchar(64) NOT NULL,
    event_id varchar(160) NOT NULL,
    payload_digest varchar(128) NOT NULL,
    status varchar(32) NOT NULL CHECK (status IN ('RECEIVED', 'PROCESSED', 'REJECTED')),
    received_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (provider, event_id)
);

-- Note: no compliance_approvals row is seeded; commercial collection fails closed until FR-PAY-002 approval.
GRANT SELECT ON platform.compliance_approvals TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.payment_transactions, platform.funding_reservations,
    platform.spending_fences, platform.inbox_events TO marketplace_app;
GRANT SELECT, INSERT ON platform.payment_events TO marketplace_app;
