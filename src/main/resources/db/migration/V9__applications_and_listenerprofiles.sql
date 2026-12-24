-- Listener applications, voice assets, listener profiles, qualifications, and rate configurations.
CREATE TABLE platform.listener_applications (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    status varchar(32) NOT NULL CHECK (status IN ('DRAFT', 'SUBMITTED', 'UNDER_REVIEW', 'APPROVED', 'REJECTED', 'WITHDRAWN')),
    declared_age integer NOT NULL CHECK (declared_age >= 18),
    display_name varchar(80) NOT NULL,
    bio varchar(500),
    avatar_catalog_id uuid REFERENCES platform.avatar_catalog(id),
    availability_summary varchar(255) NOT NULL,
    policy_version varchar(32) NOT NULL,
    submitted_at timestamptz,
    reviewer_id uuid REFERENCES platform.users(id),
    decision_reason varchar(255),
    decided_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE UNIQUE INDEX uq_open_listener_application_per_user
    ON platform.listener_applications (user_id)
    WHERE status IN ('DRAFT', 'SUBMITTED', 'UNDER_REVIEW');

CREATE TABLE platform.application_events (
    id uuid PRIMARY KEY,
    application_id uuid NOT NULL REFERENCES platform.listener_applications(id),
    from_state varchar(32),
    to_state varchar(32) NOT NULL,
    actor_id uuid NOT NULL REFERENCES platform.users(id),
    reason varchar(255) NOT NULL,
    occurred_at timestamptz NOT NULL
);

CREATE INDEX idx_application_events_app ON platform.application_events (application_id, occurred_at ASC);

CREATE TABLE platform.listener_profiles (
    user_id uuid PRIMARY KEY REFERENCES platform.users(id),
    approved_application_id uuid NOT NULL UNIQUE REFERENCES platform.listener_applications(id),
    display_name varchar(80) NOT NULL,
    bio varchar(500),
    avatar_catalog_id uuid NOT NULL REFERENCES platform.avatar_catalog(id),
    status varchar(32) NOT NULL CHECK (status IN ('PENDING_APPROVAL', 'ACTIVE', 'SUSPENDED')),
    quality_projection numeric(4, 2) NOT NULL DEFAULT 5.00,
    reliability_projection numeric(4, 2) NOT NULL DEFAULT 1.00,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE TABLE platform.listener_languages (
    id uuid PRIMARY KEY,
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    language_id uuid NOT NULL REFERENCES platform.languages(id),
    dialect_id uuid,
    qualification_status varchar(32) NOT NULL CHECK (qualification_status IN ('PENDING', 'APPROVED', 'REVOKED')),
    FOREIGN KEY (language_id, dialect_id) REFERENCES platform.dialects(language_id, id)
);

CREATE UNIQUE INDEX uq_listener_lang_dialect
    ON platform.listener_languages (listener_id, language_id, COALESCE(dialect_id, '00000000-0000-0000-0000-000000000000'::uuid));

CREATE TABLE platform.listener_intents (
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    intent_id uuid NOT NULL REFERENCES platform.conversation_intents(id),
    PRIMARY KEY (listener_id, intent_id)
);

CREATE TABLE platform.listener_styles (
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    style_id uuid NOT NULL REFERENCES platform.listening_styles(id),
    PRIMARY KEY (listener_id, style_id)
);

CREATE TABLE platform.listener_tags (
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    tag_id uuid NOT NULL REFERENCES platform.conversation_tags(id),
    PRIMARY KEY (listener_id, tag_id)
);

CREATE TABLE platform.voice_assets (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    application_id uuid NOT NULL REFERENCES platform.listener_applications(id),
    object_key varchar(255) NOT NULL UNIQUE,
    mime varchar(64) NOT NULL,
    bytes bigint NOT NULL CHECK (bytes > 0 AND bytes <= 5242880),
    duration_seconds integer NOT NULL CHECK (duration_seconds > 0 AND duration_seconds <= 60),
    checksum varchar(128) NOT NULL,
    scan_status varchar(32) NOT NULL CHECK (scan_status IN ('PENDING_UPLOAD', 'QUARANTINED', 'CLEAN', 'REJECTED')),
    review_status varchar(32) NOT NULL CHECK (review_status IN ('PENDING', 'APPROVED', 'REJECTED')),
    moderation_reason varchar(255),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_voice_assets_app ON platform.voice_assets (application_id, created_at DESC);

CREATE TABLE platform.rate_configurations (
    id uuid PRIMARY KEY,
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    policy_version varchar(32) NOT NULL,
    effective_from timestamptz NOT NULL,
    effective_to timestamptz,
    paise_per_unit bigint NOT NULL CHECK (paise_per_unit >= 0),
    unit_ms integer NOT NULL CHECK (unit_ms > 0),
    currency varchar(8) NOT NULL CHECK (currency = 'INR'),
    created_by uuid NOT NULL REFERENCES platform.users(id),
    reason varchar(255) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (effective_to IS NULL OR effective_to > effective_from)
);

CREATE INDEX idx_rate_configurations_listener ON platform.rate_configurations (listener_id, effective_from DESC);

ALTER TABLE platform.verification_records
    ADD CONSTRAINT fk_verification_application FOREIGN KEY (application_id) REFERENCES platform.listener_applications(id);
ALTER TABLE platform.training_completions
    ADD CONSTRAINT fk_training_completion_application FOREIGN KEY (application_id) REFERENCES platform.listener_applications(id);
ALTER TABLE platform.assessment_attempts
    ADD CONSTRAINT fk_assessment_attempt_application FOREIGN KEY (application_id) REFERENCES platform.listener_applications(id);

GRANT SELECT, INSERT, UPDATE ON platform.listener_applications, platform.listener_profiles,
    platform.voice_assets, platform.rate_configurations TO marketplace_app;
GRANT SELECT, INSERT ON platform.application_events TO marketplace_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON platform.listener_languages, platform.listener_intents, platform.listener_styles,
    platform.listener_tags TO marketplace_app;
