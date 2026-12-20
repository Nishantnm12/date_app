-- Foundation infrastructure only. Product modules receive their own later migrations.
CREATE TABLE platform.outbox_events (
    id uuid PRIMARY KEY,
    aggregate_type varchar(64) NOT NULL CHECK (length(trim(aggregate_type)) > 0),
    aggregate_id uuid NOT NULL,
    event_type varchar(128) NOT NULL CHECK (length(trim(event_type)) > 0),
    payload jsonb NOT NULL CHECK (jsonb_typeof(payload) = 'object'),
    occurred_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at timestamptz,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    available_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);
GRANT USAGE ON SCHEMA platform TO marketplace_app;
-- No publishing worker exists yet. Runtime is append/read only in this milestone.
GRANT SELECT, INSERT ON platform.outbox_events TO marketplace_app;
