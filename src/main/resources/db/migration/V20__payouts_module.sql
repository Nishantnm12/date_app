-- Payouts module: beneficiary verification, versioned terms, safety/finance holds, locked requests/allocations/attempts, and webhook inbox.
CREATE TABLE platform.payout_listener_locks (
    listener_id uuid PRIMARY KEY REFERENCES platform.users(id),
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.payout_beneficiaries (
    id uuid PRIMARY KEY,
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    provider varchar(64) NOT NULL,
    destination_token varchar(160) NOT NULL,
    masked_destination varchar(64) NOT NULL,
    identity_status varchar(32) NOT NULL CHECK (identity_status IN ('PENDING', 'VERIFIED', 'FAILED')),
    bank_upi_status varchar(32) NOT NULL CHECK (bank_upi_status IN ('PENDING', 'VERIFIED', 'FAILED')),
    tax_check_status varchar(32) NOT NULL CHECK (tax_check_status IN ('PENDING', 'VERIFIED', 'FAILED')),
    verified_at timestamptz,
    expires_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (provider, destination_token)
);

CREATE INDEX idx_payout_beneficiaries_listener ON platform.payout_beneficiaries (listener_id, created_at DESC);

CREATE TABLE platform.payout_terms_versions (
    id uuid PRIMARY KEY,
    version varchar(32) NOT NULL UNIQUE,
    threshold_paise bigint NOT NULL CHECK (threshold_paise >= 0),
    frequency varchar(32) NOT NULL,
    deduction_policy_ref varchar(160) NOT NULL,
    cutoff_policy_ref varchar(160) NOT NULL,
    effective_at timestamptz NOT NULL,
    created_by uuid REFERENCES platform.users(id),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.payout_terms_acknowledgements (
    id uuid PRIMARY KEY,
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    version_id uuid NOT NULL REFERENCES platform.payout_terms_versions(id),
    acknowledged_at timestamptz NOT NULL,
    UNIQUE (listener_id, version_id)
);

CREATE TABLE platform.payout_holds (
    id uuid PRIMARY KEY,
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    case_id uuid,
    reason varchar(255) NOT NULL CHECK (length(trim(reason)) > 0),
    rule_version varchar(32) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    placed_by uuid REFERENCES platform.users(id),
    released_by uuid REFERENCES platform.users(id),
    release_reason varchar(255),
    starts_at timestamptz NOT NULL,
    ends_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_payout_holds_listener_active ON platform.payout_holds (listener_id, active);

CREATE TABLE platform.payout_requests (
    id uuid PRIMARY KEY,
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    beneficiary_id uuid NOT NULL REFERENCES platform.payout_beneficiaries(id),
    amount_paise bigint NOT NULL CHECK (amount_paise > 0),
    currency varchar(8) NOT NULL CHECK (currency = 'INR'),
    state varchar(32) NOT NULL CHECK (state IN ('REQUESTED', 'APPROVED', 'DISPATCHING', 'PAID', 'FAILED', 'CANCELLED', 'HELD', 'UNKNOWN')),
    idempotency_key varchar(160) NOT NULL,
    request_digest varchar(128) NOT NULL,
    reviewer_id uuid REFERENCES platform.users(id),
    decision_reason varchar(255),
    provider varchar(64),
    latest_transfer_ref varchar(160),
    reserve_journal_id uuid UNIQUE REFERENCES platform.journals(id),
    settlement_journal_id uuid UNIQUE REFERENCES platform.journals(id),
    reversal_journal_id uuid UNIQUE REFERENCES platform.journals(id),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (listener_id, idempotency_key)
);

CREATE INDEX idx_payout_requests_listener ON platform.payout_requests (listener_id, created_at DESC);
CREATE INDEX idx_payout_requests_state ON platform.payout_requests (state, created_at DESC);

CREATE TABLE platform.payout_allocations (
    id uuid PRIMARY KEY,
    payout_id uuid NOT NULL REFERENCES platform.payout_requests(id),
    earning_id uuid NOT NULL REFERENCES platform.listener_earnings(id),
    amount_paise bigint NOT NULL CHECK (amount_paise > 0),
    state varchar(32) NOT NULL CHECK (state IN ('RESERVED', 'PAID', 'RELEASED')),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (payout_id, earning_id)
);

CREATE TABLE platform.payout_attempts (
    id uuid PRIMARY KEY,
    payout_id uuid NOT NULL REFERENCES platform.payout_requests(id),
    attempt_no integer NOT NULL CHECK (attempt_no > 0),
    provider varchar(64) NOT NULL,
    transfer_ref varchar(160),
    status varchar(32) NOT NULL CHECK (status IN ('INITIATED', 'PENDING', 'SUCCEEDED', 'FAILED', 'UNKNOWN')),
    idempotency_key varchar(160) NOT NULL UNIQUE,
    failure_reason varchar(255),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (payout_id, attempt_no),
    UNIQUE (provider, transfer_ref)
);

CREATE TABLE platform.payout_webhook_inbox (
    id uuid PRIMARY KEY,
    provider varchar(64) NOT NULL,
    event_id varchar(160) NOT NULL,
    payload_digest varchar(128) NOT NULL,
    status varchar(32) NOT NULL CHECK (status IN ('RECEIVED', 'PROCESSED', 'REJECTED')),
    received_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (provider, event_id)
);

GRANT SELECT, INSERT, UPDATE ON platform.payout_listener_locks, platform.payout_beneficiaries,
    platform.payout_holds, platform.payout_requests, platform.payout_allocations,
    platform.payout_attempts, platform.payout_webhook_inbox TO marketplace_app;
GRANT SELECT, INSERT ON platform.payout_terms_versions, platform.payout_terms_acknowledgements TO marketplace_app;
