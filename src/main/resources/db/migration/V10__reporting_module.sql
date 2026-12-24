-- Reporting and bilateral block core.
CREATE TABLE platform.report_categories (
    id uuid PRIMARY KEY,
    code varchar(64) NOT NULL UNIQUE,
    label varchar(120) NOT NULL,
    default_severity varchar(16) NOT NULL CHECK (default_severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

INSERT INTO platform.report_categories (id, code, label, default_severity, active) VALUES
    ('61111111-1111-4111-8111-111111111101', 'SEXUAL_CONTENT_OR_SOLICITATION', 'Sexual content or solicitation', 'CRITICAL', true),
    ('61111111-1111-4111-8111-111111111102', 'HARASSMENT_OR_THREATS', 'Harassment, threats, or abuse', 'HIGH', true),
    ('61111111-1111-4111-8111-111111111103', 'BLACKMAIL_OR_DOXXING', 'Blackmail, extortion, or doxxing', 'CRITICAL', true),
    ('61111111-1111-4111-8111-111111111104', 'OFF_PLATFORM_SOLICITATION', 'Off-platform contact or payment solicitation', 'HIGH', true),
    ('61111111-1111-4111-8111-111111111105', 'IMPERSONATION', 'Impersonation or misrepresentation', 'MEDIUM', true),
    ('61111111-1111-4111-8111-111111111106', 'MEDICAL_OR_CLINICAL_CLAIMS', 'Unauthorized medical or clinical advice claims', 'HIGH', true),
    ('61111111-1111-4111-8111-111111111107', 'CALL_QUALITY_OR_TECHNICAL', 'Call quality or technical disruption', 'LOW', true),
    ('61111111-1111-4111-8111-111111111108', 'OTHER', 'Other safety or conduct concern', 'MEDIUM', true);

CREATE TABLE platform.reports (
    id uuid PRIMARY KEY,
    reporter_id uuid NOT NULL REFERENCES platform.users(id),
    subject_user_id uuid NOT NULL REFERENCES platform.users(id),
    session_id uuid,
    category_id uuid NOT NULL REFERENCES platform.report_categories(id),
    severity varchar(16) NOT NULL CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    description varchar(2000) NOT NULL,
    status varchar(32) NOT NULL CHECK (status IN ('OPEN', 'UNDER_REVIEW', 'RESOLVED', 'DISMISSED')),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    CHECK (reporter_id <> subject_user_id)
);

CREATE INDEX idx_reports_reporter ON platform.reports (reporter_id, created_at DESC);
CREATE INDEX idx_reports_subject ON platform.reports (subject_user_id, created_at DESC);

CREATE TABLE platform.blocks (
    id uuid PRIMARY KEY,
    blocker_id uuid NOT NULL REFERENCES platform.users(id),
    blocked_id uuid NOT NULL REFERENCES platform.users(id),
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (blocker_id, blocked_id),
    CHECK (blocker_id <> blocked_id)
);

CREATE INDEX idx_blocks_blocker_active ON platform.blocks (blocker_id) WHERE active = true;
CREATE INDEX idx_blocks_blocked_active ON platform.blocks (blocked_id) WHERE active = true;

CREATE TABLE platform.block_events (
    id uuid PRIMARY KEY,
    block_id uuid NOT NULL REFERENCES platform.blocks(id),
    action varchar(16) NOT NULL CHECK (action IN ('BLOCKED', 'UNBLOCKED')),
    actor_id uuid NOT NULL REFERENCES platform.users(id),
    reason varchar(255),
    occurred_at timestamptz NOT NULL
);

CREATE INDEX idx_block_events_block ON platform.block_events (block_id, occurred_at ASC);

CREATE TABLE platform.reporting_session_participants (
    session_id uuid NOT NULL,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    role varchar(16) NOT NULL CHECK (role IN ('CUSTOMER', 'LISTENER')),
    PRIMARY KEY (session_id, user_id)
);

GRANT SELECT ON platform.report_categories TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.reports, platform.blocks TO marketplace_app;
GRANT SELECT, INSERT ON platform.block_events, platform.reporting_session_participants TO marketplace_app;
