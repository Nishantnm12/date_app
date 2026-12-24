-- Identity module: OTP challenges, auth sessions, refresh token families, and staff MFA credentials/challenges.
CREATE TABLE platform.otp_challenges (
    id uuid PRIMARY KEY,
    phone_lookup_digest varchar(128) NOT NULL,
    purpose varchar(32) NOT NULL CHECK (purpose IN ('LOGIN', 'ADMIN_LOGIN', 'DELETION_VERIFY')),
    challenge_digest varchar(128) NOT NULL,
    expires_at timestamptz NOT NULL,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    max_attempts integer NOT NULL DEFAULT 5 CHECK (max_attempts > 0),
    consumed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_otp_challenges_digest ON platform.otp_challenges (phone_lookup_digest, created_at DESC);

CREATE TABLE platform.auth_sessions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    device_ref varchar(128) NOT NULL,
    auth_epoch bigint NOT NULL DEFAULT 0,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_seen_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_auth_sessions_user ON platform.auth_sessions (user_id, created_at DESC);

CREATE TABLE platform.refresh_tokens (
    id uuid PRIMARY KEY,
    auth_session_id uuid NOT NULL REFERENCES platform.auth_sessions(id),
    family_id uuid NOT NULL,
    token_digest varchar(128) NOT NULL UNIQUE,
    parent_id uuid UNIQUE,
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_refresh_tokens_family ON platform.refresh_tokens (family_id);
CREATE INDEX idx_refresh_tokens_session ON platform.refresh_tokens (auth_session_id);

CREATE TABLE platform.mfa_credentials (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    type varchar(32) NOT NULL CHECK (type IN ('TOTP', 'WEBAUTHN')),
    credential_ref varchar(128) NOT NULL,
    encrypted_secret text NOT NULL,
    verified boolean NOT NULL DEFAULT false,
    revoked_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_mfa_credentials_user ON platform.mfa_credentials (user_id);

CREATE TABLE platform.mfa_challenges (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    auth_session_id uuid NOT NULL REFERENCES platform.auth_sessions(id),
    challenge_digest varchar(128) NOT NULL,
    expires_at timestamptz NOT NULL,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    consumed_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

GRANT SELECT, INSERT, UPDATE ON platform.otp_challenges TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.auth_sessions TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.refresh_tokens TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.mfa_credentials TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.mfa_challenges TO marketplace_app;
