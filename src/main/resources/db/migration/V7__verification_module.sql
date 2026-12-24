-- Verification module: provider-hosted KYC/age verification references without raw KYC document storage.
CREATE TABLE platform.verification_records (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    application_id uuid NOT NULL,
    provider varchar(64) NOT NULL,
    provider_reference varchar(160) NOT NULL,
    hosted_session_url varchar(512),
    status varchar(32) NOT NULL CHECK (status IN ('PENDING', 'VERIFIED', 'FAILED', 'EXPIRED')),
    age_over_18 boolean NOT NULL DEFAULT false,
    verified_at timestamptz,
    expires_at timestamptz,
    reason_code varchar(64),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (provider, provider_reference)
);

CREATE INDEX idx_verification_records_app ON platform.verification_records (application_id, created_at DESC);
CREATE INDEX idx_verification_records_user ON platform.verification_records (user_id, created_at DESC);

GRANT SELECT, INSERT, UPDATE ON platform.verification_records TO marketplace_app;
