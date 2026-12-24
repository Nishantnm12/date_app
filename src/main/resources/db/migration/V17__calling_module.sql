-- Calling module: immutable pre-call quotes, sessions, active_participants exclusivity, events, intervals, snapshots, feedback.
CREATE TABLE platform.session_quotes (
    id uuid PRIMARY KEY,
    customer_id uuid NOT NULL REFERENCES platform.users(id),
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    intent_id uuid NOT NULL REFERENCES platform.conversation_intents(id),
    language_id uuid NOT NULL REFERENCES platform.languages(id),
    dialect_id uuid,
    style_id uuid REFERENCES platform.listening_styles(id),
    paise_per_unit bigint NOT NULL CHECK (paise_per_unit >= 0),
    unit_ms integer NOT NULL CHECK (unit_ms > 0),
    currency varchar(8) NOT NULL CHECK (currency = 'INR'),
    billing_policy_version varchar(32) NOT NULL,
    tax_policy_version varchar(32) NOT NULL,
    disclosure_version varchar(32) NOT NULL,
    authorized_limit_paise bigint NOT NULL CHECK (authorized_limit_paise >= 0),
    expires_at timestamptz NOT NULL,
    consumed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (customer_id <> listener_id)
);

CREATE TABLE platform.sessions (
    id uuid PRIMARY KEY,
    quote_id uuid NOT NULL UNIQUE REFERENCES platform.session_quotes(id),
    customer_id uuid NOT NULL REFERENCES platform.users(id),
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    intent_id uuid NOT NULL REFERENCES platform.conversation_intents(id),
    language_id uuid NOT NULL REFERENCES platform.languages(id),
    dialect_id uuid,
    style_id uuid REFERENCES platform.listening_styles(id),
    idempotency_key varchar(160) NOT NULL,
    request_digest varchar(128) NOT NULL,
    state varchar(32) NOT NULL CHECK (state IN (
        'REQUESTED', 'RINGING', 'ACCEPTED', 'CONNECTING', 'ACTIVE', 'RECONNECTING',
        'COMPLETED', 'SETTLED', 'CANCELLED', 'EXPIRED', 'FAILED')),
    outcome varchar(64),
    room_epoch bigint NOT NULL DEFAULT 0 CHECK (room_epoch >= 0),
    requested_at timestamptz NOT NULL,
    ring_deadline timestamptz,
    connect_deadline timestamptz,
    reconnect_deadline timestamptz,
    connected_at timestamptz,
    ended_at timestamptz,
    stop_fence_at timestamptz,
    termination_reason varchar(128),
    settlement_status varchar(32) NOT NULL CHECK (settlement_status IN ('PENDING', 'SETTLED')),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    CHECK (customer_id <> listener_id),
    UNIQUE (customer_id, idempotency_key)
);

CREATE INDEX idx_sessions_customer ON platform.sessions (customer_id, requested_at DESC, id DESC);
CREATE INDEX idx_sessions_listener ON platform.sessions (listener_id, requested_at DESC, id DESC);

CREATE TABLE platform.active_participants (
    user_id uuid PRIMARY KEY REFERENCES platform.users(id),
    session_id uuid NOT NULL REFERENCES platform.sessions(id),
    role varchar(16) NOT NULL CHECK (role IN ('CUSTOMER', 'LISTENER')),
    reservation_epoch bigint NOT NULL,
    reserved_at timestamptz NOT NULL
);

CREATE TABLE platform.session_participants (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES platform.sessions(id),
    user_id uuid NOT NULL REFERENCES platform.users(id),
    role varchar(16) NOT NULL CHECK (role IN ('CUSTOMER', 'LISTENER')),
    connected boolean NOT NULL DEFAULT false,
    joined_at timestamptz,
    left_at timestamptz,
    UNIQUE (session_id, user_id),
    UNIQUE (session_id, role)
);

CREATE TABLE platform.session_events (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES platform.sessions(id),
    sequence integer NOT NULL CHECK (sequence > 0),
    from_state varchar(32),
    to_state varchar(32) NOT NULL,
    actor_id uuid,
    source varchar(32) NOT NULL,
    event_key varchar(160) NOT NULL,
    occurred_at timestamptz NOT NULL,
    UNIQUE (session_id, sequence),
    UNIQUE (session_id, event_key)
);

CREATE TABLE platform.billable_intervals (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES platform.sessions(id),
    start_at timestamptz NOT NULL,
    end_at timestamptz,
    start_evidence_id uuid NOT NULL,
    end_evidence_id uuid,
    revision integer NOT NULL DEFAULT 1,
    CHECK (end_at IS NULL OR end_at >= start_at)
);

CREATE INDEX idx_billable_intervals_session ON platform.billable_intervals (session_id, start_at ASC);

CREATE TABLE platform.rate_snapshots (
    session_id uuid PRIMARY KEY REFERENCES platform.sessions(id),
    rate_version varchar(32) NOT NULL,
    billing_policy_version varchar(32) NOT NULL,
    unit_ms integer NOT NULL CHECK (unit_ms > 0),
    paise_per_unit bigint NOT NULL CHECK (paise_per_unit >= 0),
    split_policy_version varchar(32) NOT NULL,
    authorized_limit_paise bigint NOT NULL CHECK (authorized_limit_paise >= 0),
    currency varchar(8) NOT NULL CHECK (currency = 'INR'),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.quality_feedback (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL REFERENCES platform.sessions(id),
    author_id uuid NOT NULL REFERENCES platform.users(id),
    rating integer NOT NULL CHECK (rating >= 1 AND rating <= 5),
    comment varchar(500),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (session_id, author_id)
);

GRANT SELECT, INSERT, UPDATE ON platform.session_quotes, platform.sessions,
    platform.session_participants, platform.billable_intervals TO marketplace_app;
GRANT SELECT, INSERT, DELETE ON platform.active_participants TO marketplace_app;
GRANT SELECT, INSERT ON platform.session_events, platform.rate_snapshots, platform.quality_feedback TO marketplace_app;
