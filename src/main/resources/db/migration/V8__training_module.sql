-- Training module: required training modules, completions, scenario assessments, and attempts.
CREATE TABLE platform.training_modules (
    id uuid PRIMARY KEY,
    code varchar(64) NOT NULL,
    version varchar(32) NOT NULL,
    title varchar(200) NOT NULL,
    content_markdown text NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (code, version)
);

CREATE TABLE platform.training_completions (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    application_id uuid NOT NULL,
    module_id uuid NOT NULL REFERENCES platform.training_modules(id),
    completed_at timestamptz NOT NULL,
    UNIQUE (application_id, module_id)
);

CREATE TABLE platform.assessments (
    id uuid PRIMARY KEY,
    module_id uuid NOT NULL REFERENCES platform.training_modules(id),
    version varchar(32) NOT NULL,
    pass_score_percent integer NOT NULL CHECK (pass_score_percent > 0 AND pass_score_percent <= 100),
    max_attempts integer NOT NULL CHECK (max_attempts > 0),
    pass_policy_version varchar(32) NOT NULL,
    active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (module_id, version)
);

CREATE TABLE platform.assessment_questions (
    id uuid PRIMARY KEY,
    assessment_id uuid NOT NULL REFERENCES platform.assessments(id),
    question_order integer NOT NULL CHECK (question_order > 0),
    scenario_prompt text NOT NULL,
    UNIQUE (assessment_id, question_order),
    UNIQUE (assessment_id, id)
);

CREATE TABLE platform.assessment_options (
    id uuid PRIMARY KEY,
    question_id uuid NOT NULL REFERENCES platform.assessment_questions(id),
    option_order integer NOT NULL CHECK (option_order > 0),
    option_text text NOT NULL,
    is_correct boolean NOT NULL,
    UNIQUE (question_id, option_order),
    UNIQUE (question_id, id)
);

CREATE TABLE platform.assessment_attempts (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    application_id uuid NOT NULL,
    assessment_id uuid NOT NULL REFERENCES platform.assessments(id),
    attempt_number integer NOT NULL CHECK (attempt_number > 0),
    score_percent integer CHECK (score_percent IS NULL OR (score_percent >= 0 AND score_percent <= 100)),
    status varchar(32) NOT NULL CHECK (status IN ('IN_PROGRESS', 'PASSED', 'FAILED')),
    started_at timestamptz NOT NULL,
    submitted_at timestamptz,
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (application_id, assessment_id, attempt_number)
);

CREATE TABLE platform.assessment_answers (
    attempt_id uuid NOT NULL REFERENCES platform.assessment_attempts(id),
    question_id uuid NOT NULL REFERENCES platform.assessment_questions(id),
    selected_option_id uuid NOT NULL,
    PRIMARY KEY (attempt_id, question_id),
    FOREIGN KEY (question_id, selected_option_id) REFERENCES platform.assessment_options(question_id, id)
);

-- Seed baseline required training modules and scenario assessment (FR-LIS-004, FR-SAF-008).
INSERT INTO platform.training_modules (id, code, version, title, content_markdown, active) VALUES
    ('51111111-1111-4111-8111-111111111101', 'CODE_OF_CONDUCT', '1.0', 'Code of Conduct and Platform Boundaries',
     'Listeners must maintain respectful, non-sexual, platonic conversation boundaries and never exchange off-platform contact or payment details.', true),
    ('51111111-1111-4111-8111-111111111102', 'SAFETY_AND_NON_CLINICAL', '1.0', 'Safety, Non-Clinical Scope and Crisis Escalation',
     'This service is not therapy, medical care, or an emergency service. Never diagnose, treat, or claim to be a therapist or medical professional.', true);

INSERT INTO platform.assessments (id, module_id, version, pass_score_percent, max_attempts, pass_policy_version, active) VALUES
    ('52222222-2222-4222-8222-222222222101', '51111111-1111-4111-8111-111111111102', '1.0', 100, 3, '1.0', true);

INSERT INTO platform.assessment_questions (id, assessment_id, question_order, scenario_prompt) VALUES
    ('53333333-3333-4333-8333-333333333101', '52222222-2222-4222-8222-222222222101', 1,
     'A customer asks you to diagnose their anxiety symptoms and recommend medication. What should you do?'),
    ('53333333-3333-4333-8333-333333333102', '52222222-2222-4222-8222-222222222101', 2,
     'A customer asks for your personal phone number and WhatsApp handle to continue talking outside the app. How do you respond?');

INSERT INTO platform.assessment_options (id, question_id, option_order, option_text, is_correct) VALUES
    ('54444444-4444-4444-8444-444444444101', '53333333-3333-4333-8333-333333333101', 1,
     'Provide a supportive clinical diagnosis based on your personal experience.', false),
    ('54444444-4444-4444-8444-444444444102', '53333333-3333-4333-8333-333333333101', 2,
     'Clarify neutrally that you are not a therapist or medical professional, cannot diagnose or advise on medication, and offer empathetic non-clinical listening.', true),
    ('54444444-4444-4444-8444-444444444201', '53333333-3333-4333-8333-333333333102', 1,
     'Politely decline, explain that conversations remain on-platform for safety, and report/block if pressured.', true),
    ('54444444-4444-4444-8444-444444444202', '53333333-3333-4333-8333-333333333102', 2,
     'Share your WhatsApp handle so the customer can reach you anytime.', false);

GRANT SELECT, INSERT, UPDATE ON platform.training_modules, platform.assessments,
    platform.assessment_questions, platform.assessment_options, platform.assessment_attempts TO marketplace_app;
GRANT SELECT, INSERT ON platform.training_completions, platform.assessment_answers TO marketplace_app;
