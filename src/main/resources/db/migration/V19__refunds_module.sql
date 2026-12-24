-- Refund reviews, cumulative bounded refunds, and append-only refund lifecycle events.
CREATE TABLE platform.refund_reviews (
    id uuid PRIMARY KEY,
    payment_id uuid NOT NULL REFERENCES platform.payment_transactions(id),
    requested_by uuid REFERENCES platform.users(id),
    amount_paise bigint NOT NULL CHECK (amount_paise > 0),
    reason varchar(255) NOT NULL CHECK (length(trim(reason)) > 0),
    status varchar(32) NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED')),
    reviewer_id uuid REFERENCES platform.users(id),
    decision_reason varchar(255),
    decided_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_refund_reviews_status ON platform.refund_reviews (status, created_at DESC);

CREATE TABLE platform.refunds (
    id uuid PRIMARY KEY,
    payment_id uuid NOT NULL REFERENCES platform.payment_transactions(id),
    review_id uuid REFERENCES platform.refund_reviews(id),
    provider varchar(64) NOT NULL,
    provider_refund_ref varchar(160) UNIQUE,
    amount_paise bigint NOT NULL CHECK (amount_paise > 0),
    currency varchar(8) NOT NULL CHECK (currency = 'INR'),
    state varchar(32) NOT NULL CHECK (state IN ('PENDING', 'SUCCEEDED', 'FAILED', 'UNKNOWN')),
    reason varchar(255) NOT NULL CHECK (length(trim(reason)) > 0),
    idempotency_key varchar(160) NOT NULL UNIQUE,
    request_digest varchar(128) NOT NULL,
    executed_by uuid REFERENCES platform.users(id),
    journal_id uuid UNIQUE REFERENCES platform.journals(id),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_refunds_payment ON platform.refunds (payment_id, created_at DESC);

CREATE TABLE platform.refund_events (
    id uuid PRIMARY KEY,
    refund_id uuid NOT NULL REFERENCES platform.refunds(id),
    from_state varchar(32),
    to_state varchar(32) NOT NULL CHECK (to_state IN ('PENDING', 'SUCCEEDED', 'FAILED', 'UNKNOWN')),
    event_type varchar(64) NOT NULL,
    source_ref varchar(160),
    actor_id uuid REFERENCES platform.users(id),
    occurred_at timestamptz NOT NULL
);

CREATE INDEX idx_refund_events_refund ON platform.refund_events (refund_id, occurred_at ASC);

GRANT SELECT, INSERT, UPDATE ON platform.refund_reviews, platform.refunds TO marketplace_app;
GRANT SELECT, INSERT ON platform.refund_events TO marketplace_app;
