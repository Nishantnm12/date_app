-- Safety restrictions core: warnings, temporary restrictions, call/account suspensions, permanent bans.
CREATE TABLE platform.restrictions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    scope varchar(32) NOT NULL CHECK (scope IN ('WARNING', 'TEMPORARY_RESTRICTION', 'CALL_SUSPENSION', 'ACCOUNT_SUSPENSION', 'PERMANENT_BAN')),
    reason varchar(255) NOT NULL CHECK (length(trim(reason)) > 0),
    source_action_id uuid,
    actor_id uuid NOT NULL REFERENCES platform.users(id),
    starts_at timestamptz NOT NULL,
    ends_at timestamptz,
    status varchar(16) NOT NULL CHECK (status IN ('ACTIVE', 'EXPIRED', 'LIFTED')),
    lifted_by uuid REFERENCES platform.users(id),
    lifted_reason varchar(255),
    lifted_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    CHECK (ends_at IS NULL OR ends_at > starts_at)
);

CREATE INDEX idx_restrictions_user_active ON platform.restrictions (user_id, status, starts_at, ends_at);

GRANT SELECT, INSERT, UPDATE ON platform.restrictions TO marketplace_app;
