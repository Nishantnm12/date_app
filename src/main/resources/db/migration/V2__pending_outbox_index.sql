CREATE INDEX outbox_pending_delivery_idx
    ON platform.outbox_events (available_at, created_at, id)
    WHERE published_at IS NULL;
