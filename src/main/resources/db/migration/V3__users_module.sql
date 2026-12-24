-- Users module: accounts, encrypted private contacts, versioned policies, consents, and deletion requests.
CREATE TABLE platform.users (
    id uuid PRIMARY KEY,
    account_state varchar(32) NOT NULL CHECK (account_state IN ('ONBOARDING', 'ACTIVE', 'SUSPENDED', 'PENDING_DELETION', 'DELETED')),
    adult_status varchar(32) NOT NULL CHECK (adult_status IN ('UNKNOWN', 'ATTESTED', 'VERIFIED', 'REJECTED')),
    adult_verified_at timestamptz,
    eligibility_version bigint NOT NULL DEFAULT 0 CHECK (eligibility_version >= 0),
    display_name varchar(80),
    locale varchar(16) NOT NULL DEFAULT 'en-IN',
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    deleted_at timestamptz,
    version bigint NOT NULL DEFAULT 0
);

CREATE TABLE platform.user_contacts (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL UNIQUE REFERENCES platform.users(id),
    phone_ciphertext text NOT NULL,
    phone_lookup_digest varchar(128) NOT NULL UNIQUE,
    key_version integer NOT NULL CHECK (key_version > 0),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.policy_versions (
    id uuid PRIMARY KEY,
    kind varchar(32) NOT NULL CHECK (kind IN ('TERMS', 'PRIVACY', 'COMMUNITY_GUIDELINES')),
    version varchar(32) NOT NULL,
    title varchar(200) NOT NULL,
    content_digest varchar(128) NOT NULL,
    effective_at timestamptz NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (kind, version)
);

CREATE TABLE platform.consent_records (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    policy_version_id uuid NOT NULL REFERENCES platform.policy_versions(id),
    accepted_at timestamptz NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_consent_records_user_policy ON platform.consent_records (user_id, policy_version_id);

CREATE TABLE platform.deletion_requests (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    status varchar(32) NOT NULL CHECK (status IN ('PENDING_VERIFICATION', 'SCHEDULED', 'HELD', 'COMPLETED', 'CANCELLED')),
    source varchar(32) NOT NULL CHECK (source IN ('IN_APP', 'PUBLIC_WEB')),
    opaque_token_digest varchar(128) UNIQUE,
    legal_hold_reason varchar(255),
    requested_at timestamptz NOT NULL,
    verified_at timestamptz,
    scheduled_erasure_at timestamptz,
    completed_at timestamptz,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_deletion_requests_user ON platform.deletion_requests (user_id, requested_at DESC);

INSERT INTO platform.policy_versions (id, kind, version, title, content_digest, effective_at, active)
VALUES
    ('11111111-1111-4111-8111-111111111101', 'TERMS', '1.0', 'Terms of Service', 'sha256:terms-v1', CURRENT_TIMESTAMP, true),
    ('11111111-1111-4111-8111-111111111102', 'PRIVACY', '1.0', 'Privacy Policy', 'sha256:privacy-v1', CURRENT_TIMESTAMP, true),
    ('11111111-1111-4111-8111-111111111103', 'COMMUNITY_GUIDELINES', '1.0', 'Community Guidelines', 'sha256:guidelines-v1', CURRENT_TIMESTAMP, true);

GRANT SELECT, INSERT, UPDATE ON platform.users TO marketplace_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON platform.user_contacts TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.policy_versions TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.consent_records TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.deletion_requests TO marketplace_app;
