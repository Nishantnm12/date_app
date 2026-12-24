-- Presence module: durable listener eligibility/reservation fence and scheduled availability slots.
CREATE TABLE platform.listener_eligibility (
    listener_id uuid PRIMARY KEY REFERENCES platform.users(id),
    available_intent boolean NOT NULL DEFAULT false,
    active_reservation_session_id uuid,
    reservation_expires_at timestamptz,
    status_version bigint NOT NULL DEFAULT 0 CHECK (status_version >= 0),
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE TABLE platform.availability_slots (
    id uuid PRIMARY KEY,
    listener_id uuid NOT NULL REFERENCES platform.users(id),
    starts_at timestamptz NOT NULL,
    ends_at timestamptz NOT NULL,
    time_zone varchar(64) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (ends_at > starts_at)
);

CREATE INDEX idx_availability_slots_listener ON platform.availability_slots (listener_id, starts_at, ends_at);

GRANT SELECT, INSERT, UPDATE ON platform.listener_eligibility TO marketplace_app;
GRANT SELECT, INSERT, UPDATE, DELETE ON platform.availability_slots TO marketplace_app;
