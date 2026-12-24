-- Reconciliation runs and immutable discrepancy/resolution tracking.
CREATE TABLE platform.reconciliation_runs (
    id uuid PRIMARY KEY,
    provider varchar(64) NOT NULL,
    period_start timestamptz NOT NULL,
    period_end timestamptz NOT NULL,
    status varchar(32) NOT NULL CHECK (status IN ('COMPLETED', 'DISCREPANCIES_FOUND')),
    total_items integer NOT NULL DEFAULT 0 CHECK (total_items >= 0),
    discrepancy_count integer NOT NULL DEFAULT 0 CHECK (discrepancy_count >= 0),
    initiated_by uuid REFERENCES platform.users(id),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at timestamptz NOT NULL,
    version bigint NOT NULL DEFAULT 0,
    CHECK (period_end >= period_start)
);

CREATE INDEX idx_reconciliation_runs_created ON platform.reconciliation_runs (created_at DESC);

CREATE TABLE platform.reconciliation_items (
    id uuid PRIMARY KEY,
    run_id uuid NOT NULL REFERENCES platform.reconciliation_runs(id),
    item_type varchar(32) NOT NULL CHECK (item_type IN ('PAYMENT', 'REFUND', 'PAYOUT', 'LEDGER_INVARIANT')),
    provider_ref varchar(160),
    internal_ref_id uuid,
    expected_paise bigint NOT NULL DEFAULT 0,
    observed_paise bigint NOT NULL DEFAULT 0,
    status varchar(32) NOT NULL CHECK (status IN ('MATCHED', 'MISSING_LOCAL', 'MISSING_PROVIDER', 'AMOUNT_MISMATCH', 'STATUS_MISMATCH', 'RESOLVED')),
    resolution_action varchar(64),
    resolution_reason varchar(255),
    resolved_by uuid REFERENCES platform.users(id),
    resolved_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE INDEX idx_reconciliation_items_run ON platform.reconciliation_items (run_id, status);

GRANT SELECT, INSERT, UPDATE ON platform.reconciliation_runs, platform.reconciliation_items TO marketplace_app;
