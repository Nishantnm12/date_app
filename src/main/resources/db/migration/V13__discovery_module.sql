-- Discovery module: versioned ranking configurations and idempotent Instant Match attempts.
INSERT INTO platform.permissions (id, code, description) VALUES
    ('33333333-3333-4333-8333-333333333023', 'ranking.manage', 'Manage discovery ranking configurations');

INSERT INTO platform.role_permissions (role_id, permission_id)
SELECT role_id, '33333333-3333-4333-8333-333333333023'
FROM (VALUES
    ('22222222-2222-4222-8222-222222222006'::uuid),
    ('22222222-2222-4222-8222-222222222007'::uuid)
) AS r(role_id);

CREATE TABLE platform.ranking_configurations (
    id uuid PRIMARY KEY,
    version varchar(32) NOT NULL UNIQUE,
    intent_weight numeric(5, 4) NOT NULL CHECK (intent_weight >= 0),
    language_weight numeric(5, 4) NOT NULL CHECK (language_weight >= 0),
    style_weight numeric(5, 4) NOT NULL CHECK (style_weight >= 0),
    availability_weight numeric(5, 4) NOT NULL CHECK (availability_weight >= 0),
    reliability_weight numeric(5, 4) NOT NULL CHECK (reliability_weight >= 0),
    quality_weight numeric(5, 4) NOT NULL CHECK (quality_weight >= 0),
    repeat_weight numeric(5, 4) NOT NULL CHECK (repeat_weight >= 0),
    active boolean NOT NULL DEFAULT true,
    approved_by uuid REFERENCES platform.users(id),
    reason varchar(255) NOT NULL,
    effective_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO platform.ranking_configurations (
    id, version, intent_weight, language_weight, style_weight, availability_weight,
    reliability_weight, quality_weight, repeat_weight, active, approved_by, reason, effective_at
) VALUES (
    '71111111-1111-4111-8111-111111111101', '1.0',
    0.2000, 0.2000, 0.1500, 0.1500, 0.1000, 0.1000, 0.1000,
    true, null, 'Initial baseline 7-factor ranking weights', CURRENT_TIMESTAMP
);

CREATE TABLE platform.match_attempts (
    id uuid PRIMARY KEY,
    customer_id uuid NOT NULL REFERENCES platform.users(id),
    idempotency_key varchar(128) NOT NULL,
    request_digest varchar(128) NOT NULL,
    status varchar(32) NOT NULL CHECK (status IN ('MATCHED', 'UNAVAILABLE')),
    matched_listener_id uuid REFERENCES platform.users(id),
    reserved_session_id uuid,
    rate_paise_per_unit bigint,
    rate_unit_ms integer,
    rate_policy_version varchar(32),
    ranking_version varchar(32) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (customer_id, idempotency_key)
);

CREATE INDEX idx_match_attempts_customer ON platform.match_attempts (customer_id, created_at DESC);

GRANT SELECT, INSERT, UPDATE ON platform.ranking_configurations TO marketplace_app;
GRANT SELECT, INSERT ON platform.match_attempts TO marketplace_app;
