-- Earnings and settlement projection module: listener earnings, lifecycle events, and allocation buckets.
CREATE TABLE platform.listener_earnings (
    id uuid PRIMARY KEY,
    settlement_id uuid NOT NULL UNIQUE REFERENCES platform.session_settlements(id),
    session_id uuid NOT NULL UNIQUE REFERENCES platform.sessions(id),
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    journal_id uuid NOT NULL UNIQUE REFERENCES platform.journals(id),
    gross_paise bigint NOT NULL CHECK (gross_paise > 0),
    platform_fee_paise bigint NOT NULL CHECK (platform_fee_paise >= 0),
    tax_paise bigint NOT NULL CHECK (tax_paise >= 0),
    net_earning_paise bigint NOT NULL CHECK (net_earning_paise >= 0),
    rate_policy_version varchar(32) NOT NULL,
    calculation_version varchar(32) NOT NULL,
    state varchar(32) NOT NULL CHECK (state IN ('PENDING', 'AVAILABLE', 'PAYOUT_REQUESTED', 'PAID', 'HELD', 'REVERSED')),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_listener_earnings_listener ON platform.listener_earnings (listener_id, created_at DESC);

CREATE TABLE platform.earning_lifecycle_events (
    id uuid PRIMARY KEY,
    earning_id uuid NOT NULL REFERENCES platform.listener_earnings(id),
    state varchar(32) NOT NULL CHECK (state IN ('PENDING', 'AVAILABLE', 'PAYOUT_REQUESTED', 'PAID', 'HELD', 'REVERSED')),
    amount_paise bigint NOT NULL CHECK (amount_paise >= 0),
    source_ref varchar(160) NOT NULL,
    occurred_at timestamptz NOT NULL
);

CREATE TABLE platform.earning_allocations (
    earning_id uuid PRIMARY KEY REFERENCES platform.listener_earnings(id),
    pending_paise bigint NOT NULL DEFAULT 0 CHECK (pending_paise >= 0),
    available_paise bigint NOT NULL DEFAULT 0 CHECK (available_paise >= 0),
    payout_requested_paise bigint NOT NULL DEFAULT 0 CHECK (payout_requested_paise >= 0),
    paid_paise bigint NOT NULL DEFAULT 0 CHECK (paid_paise >= 0),
    held_paise bigint NOT NULL DEFAULT 0 CHECK (held_paise >= 0),
    reversed_paise bigint NOT NULL DEFAULT 0 CHECK (reversed_paise >= 0),
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

GRANT SELECT, INSERT, UPDATE ON platform.listener_earnings, platform.earning_allocations TO marketplace_app;
GRANT SELECT, INSERT ON platform.earning_lifecycle_events TO marketplace_app;
