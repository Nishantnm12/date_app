-- RTC module: audio-only room provisioning, normalized media connections, and signed webhook deduplication.
CREATE TABLE platform.rtc_rooms (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL UNIQUE,
    provider varchar(64) NOT NULL,
    provider_room_id varchar(160) NOT NULL,
    epoch bigint NOT NULL CHECK (epoch > 0),
    status varchar(32) NOT NULL CHECK (status IN ('PROVISIONED', 'CLOSED')),
    audio_only boolean NOT NULL DEFAULT true CHECK (audio_only = true),
    recording_enabled boolean NOT NULL DEFAULT false CHECK (recording_enabled = false),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    closed_at timestamptz,
    version bigint NOT NULL DEFAULT 0,
    UNIQUE (provider, provider_room_id)
);

CREATE TABLE platform.rtc_provider_events (
    id uuid PRIMARY KEY,
    provider varchar(64) NOT NULL,
    event_id varchar(160) NOT NULL,
    room_id uuid REFERENCES platform.rtc_rooms(id),
    participant_ref varchar(160),
    event_type varchar(32) NOT NULL CHECK (event_type IN ('PARTICIPANT_JOINED', 'PARTICIPANT_LEFT', 'ROOM_CLOSED', 'RECORDING_ATTEMPTED')),
    provider_at timestamptz NOT NULL,
    received_at timestamptz NOT NULL,
    verification_status varchar(32) NOT NULL CHECK (verification_status IN ('VERIFIED', 'REJECTED')),
    payload_digest varchar(128) NOT NULL,
    processing_status varchar(32) NOT NULL CHECK (processing_status IN ('PROCESSED', 'DUPLICATE', 'REJECTED')),
    UNIQUE (provider, event_id)
);

CREATE TABLE platform.rtc_connections (
    id uuid PRIMARY KEY,
    room_id uuid NOT NULL REFERENCES platform.rtc_rooms(id),
    user_id uuid NOT NULL REFERENCES platform.users(id),
    connection_epoch bigint NOT NULL CHECK (connection_epoch > 0),
    joined_at timestamptz NOT NULL,
    left_at timestamptz,
    CHECK (left_at IS NULL OR left_at >= joined_at),
    UNIQUE (room_id, user_id, connection_epoch)
);

CREATE INDEX idx_rtc_connections_room ON platform.rtc_connections (room_id, joined_at ASC);

GRANT SELECT, INSERT, UPDATE ON platform.rtc_rooms, platform.rtc_connections TO marketplace_app;
GRANT SELECT, INSERT ON platform.rtc_provider_events TO marketplace_app;
