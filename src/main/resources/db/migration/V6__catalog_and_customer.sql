-- Catalog vocabulary and Customer profiles/preferences.
CREATE TABLE platform.languages (
    id uuid PRIMARY KEY,
    code varchar(32) NOT NULL UNIQUE,
    name varchar(100) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.dialects (
    id uuid PRIMARY KEY,
    language_id uuid NOT NULL REFERENCES platform.languages(id),
    code varchar(64) NOT NULL,
    name varchar(120) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (language_id, code),
    UNIQUE (language_id, id)
);

CREATE TABLE platform.conversation_intents (
    id uuid PRIMARY KEY,
    code varchar(64) NOT NULL UNIQUE,
    name varchar(120) NOT NULL,
    description varchar(255) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.conversation_tags (
    id uuid PRIMARY KEY,
    code varchar(64) NOT NULL UNIQUE,
    name varchar(120) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.listening_styles (
    id uuid PRIMARY KEY,
    code varchar(64) NOT NULL UNIQUE,
    name varchar(120) NOT NULL,
    description varchar(255) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.avatar_catalog (
    id uuid PRIMARY KEY,
    code varchar(64) NOT NULL UNIQUE,
    display_label varchar(100) NOT NULL,
    asset_key varchar(255) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Seed baseline catalog vocabulary including exact four SRS listening styles.
INSERT INTO platform.languages (id, code, name, active) VALUES
    ('41111111-1111-4111-8111-111111111101', 'en', 'English', true),
    ('41111111-1111-4111-8111-111111111102', 'hi', 'Hindi', true),
    ('41111111-1111-4111-8111-111111111103', 'ta', 'Tamil', true),
    ('41111111-1111-4111-8111-111111111104', 'te', 'Telugu', true);

INSERT INTO platform.dialects (id, language_id, code, name, active) VALUES
    ('42222222-2222-4222-8222-222222222101', '41111111-1111-4111-8111-111111111101', 'en-IN', 'Indian English', true),
    ('42222222-2222-4222-8222-222222222102', '41111111-1111-4111-8111-111111111102', 'hi-IN-north', 'North Indian Hindi', true),
    ('42222222-2222-4222-8222-222222222103', '41111111-1111-4111-8111-111111111102', 'hi-IN-mumbai', 'Mumbai Hindi', true);

INSERT INTO platform.conversation_intents (id, code, name, description, active) VALUES
    ('43333333-3333-4333-8333-333333333101', 'VENT_AND_FEEL_HEARD', 'Vent and feel heard', 'Share everyday stress or feelings with an empathetic listener', true),
    ('43333333-3333-4333-8333-333333333102', 'CAREER_AND_STUDY_STRESS', 'Career and study stress', 'Talk through work, exam, or transition pressures', true),
    ('43333333-3333-4333-8333-333333333103', 'DAILY_LIFE_AND_LONELINESS', 'Daily life and loneliness', 'Casual supportive conversation for feeling connected', true);

INSERT INTO platform.conversation_tags (id, code, name, active) VALUES
    ('44444444-4444-4444-8444-444444444101', 'WORK_LIFE', 'Work & career', true),
    ('44444444-4444-4444-8444-444444444102', 'EXAMS_STUDY', 'Exams & study', true),
    ('44444444-4444-4444-8444-444444444103', 'FAMILY_DYNAMICS', 'Family & relationships', true),
    ('44444444-4444-4444-8444-444444444104', 'LIGHT_CHAT', 'Light chat', true);

INSERT INTO platform.listening_styles (id, code, name, description, active) VALUES
    ('45555555-5555-4555-8555-555555555101', 'LISTEN_WITHOUT_ADVICE', 'Listen without advice', 'Hold space and listen empathetically without giving unsolicited advice', true),
    ('45555555-5555-4555-8555-555555555102', 'ASK_REFLECTIVE_QUESTIONS', 'Ask reflective questions', 'Ask gentle open-ended questions to help explore thoughts', true),
    ('45555555-5555-4555-8555-555555555103', 'PRACTICAL_DISCUSSION', 'Practical discussion', 'Discuss practical everyday steps without clinical claims', true),
    ('45555555-5555-4555-8555-555555555104', 'LIGHT_CASUAL', 'Light or casual conversation', 'Warm, low-pressure everyday conversation', true);

INSERT INTO platform.avatar_catalog (id, code, display_label, asset_key, active) VALUES
    ('46666666-6666-4666-8666-666666666101', 'AVATAR_CALM_WAVE', 'Calm Wave', 'catalog/avatars/calm-wave.svg', true),
    ('46666666-6666-4666-8666-666666666102', 'AVATAR_WARM_SUN', 'Warm Sun', 'catalog/avatars/warm-sun.svg', true),
    ('46666666-6666-4666-8666-666666666103', 'AVATAR_QUIET_LEAF', 'Quiet Leaf', 'catalog/avatars/quiet-leaf.svg', true);

CREATE TABLE platform.customer_profiles (
    user_id uuid PRIMARY KEY REFERENCES platform.users(id),
    display_name varchar(80) NOT NULL,
    avatar_catalog_id uuid NOT NULL REFERENCES platform.avatar_catalog(id),
    daily_spend_limit_paise bigint CHECK (daily_spend_limit_paise IS NULL OR daily_spend_limit_paise >= 0),
    weekly_spend_limit_paise bigint CHECK (weekly_spend_limit_paise IS NULL OR weekly_spend_limit_paise >= 0),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0,
    CHECK (daily_spend_limit_paise IS NULL OR weekly_spend_limit_paise IS NULL OR weekly_spend_limit_paise >= daily_spend_limit_paise)
);

CREATE TABLE platform.customer_preferences (
    user_id uuid PRIMARY KEY REFERENCES platform.users(id),
    intent_id uuid NOT NULL REFERENCES platform.conversation_intents(id),
    preferred_style_id uuid NOT NULL REFERENCES platform.listening_styles(id),
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE TABLE platform.customer_languages (
    customer_id uuid NOT NULL REFERENCES platform.users(id),
    language_id uuid NOT NULL REFERENCES platform.languages(id),
    PRIMARY KEY (customer_id, language_id)
);

CREATE TABLE platform.customer_dialects (
    customer_id uuid NOT NULL REFERENCES platform.users(id),
    language_id uuid NOT NULL,
    dialect_id uuid NOT NULL,
    PRIMARY KEY (customer_id, dialect_id),
    FOREIGN KEY (customer_id, language_id) REFERENCES platform.customer_languages(customer_id, language_id) ON DELETE CASCADE,
    FOREIGN KEY (language_id, dialect_id) REFERENCES platform.dialects(language_id, id)
);

CREATE TABLE platform.customer_tags (
    customer_id uuid NOT NULL REFERENCES platform.users(id),
    tag_id uuid NOT NULL REFERENCES platform.conversation_tags(id),
    PRIMARY KEY (customer_id, tag_id)
);

CREATE TABLE platform.repeat_listener_preferences (
    customer_id uuid NOT NULL REFERENCES platform.users(id),
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (customer_id, listener_id),
    CHECK (customer_id <> listener_id)
);

GRANT SELECT ON platform.languages, platform.dialects, platform.conversation_intents,
    platform.conversation_tags, platform.listening_styles, platform.avatar_catalog TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.customer_profiles, platform.customer_preferences TO marketplace_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON platform.customer_languages, platform.customer_dialects,
    platform.customer_tags, platform.repeat_listener_preferences TO marketplace_app;
