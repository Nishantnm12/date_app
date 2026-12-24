-- Double-entry immutable financial ledger with database-enforced balance and immutability triggers.
CREATE TABLE platform.financial_accounts (
    id uuid PRIMARY KEY,
    owner_user_id uuid REFERENCES platform.users(id),
    code varchar(64) NOT NULL,
    currency varchar(8) NOT NULL CHECK (currency = 'INR'),
    account_type varchar(24) NOT NULL CHECK (account_type IN ('ASSET', 'LIABILITY', 'INCOME', 'EXPENSE')),
    normal_side varchar(8) NOT NULL CHECK (normal_side IN ('DEBIT', 'CREDIT')),
    status varchar(16) NOT NULL CHECK (status IN ('ACTIVE', 'FROZEN', 'CLOSED')),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uq_financial_accounts_user
    ON platform.financial_accounts (owner_user_id, code, currency)
    WHERE owner_user_id IS NOT NULL;

CREATE UNIQUE INDEX uq_financial_accounts_system
    ON platform.financial_accounts (code, currency)
    WHERE owner_user_id IS NULL;

CREATE TABLE platform.journals (
    id uuid PRIMARY KEY,
    business_type varchar(64) NOT NULL,
    business_id uuid NOT NULL,
    idempotency_key varchar(160) NOT NULL UNIQUE,
    reversal_of uuid UNIQUE REFERENCES platform.journals(id),
    posted_at timestamptz NOT NULL,
    currency varchar(8) NOT NULL CHECK (currency = 'INR'),
    reason varchar(255) NOT NULL,
    request_digest varchar(128) NOT NULL,
    tx_xid xid8 NOT NULL DEFAULT pg_current_xact_id(),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_journals_business ON platform.journals (business_type, business_id);
CREATE INDEX idx_journals_posted ON platform.journals (posted_at DESC, id DESC);

CREATE TABLE platform.ledger_entries (
    id uuid PRIMARY KEY,
    journal_id uuid NOT NULL REFERENCES platform.journals(id),
    line_no integer NOT NULL CHECK (line_no > 0),
    account_id uuid NOT NULL REFERENCES platform.financial_accounts(id),
    side varchar(8) NOT NULL CHECK (side IN ('DEBIT', 'CREDIT')),
    amount_paise bigint NOT NULL CHECK (amount_paise > 0),
    currency varchar(8) NOT NULL CHECK (currency = 'INR'),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (journal_id, line_no)
);

CREATE INDEX idx_ledger_entries_account_journal ON platform.ledger_entries (account_id, journal_id);

CREATE TABLE platform.account_balances (
    account_id uuid PRIMARY KEY REFERENCES platform.financial_accounts(id),
    debit_total_paise bigint NOT NULL DEFAULT 0 CHECK (debit_total_paise >= 0),
    credit_total_paise bigint NOT NULL DEFAULT 0 CHECK (credit_total_paise >= 0),
    updated_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version bigint NOT NULL DEFAULT 0
);

CREATE TABLE platform.session_settlements (
    id uuid PRIMARY KEY,
    session_id uuid NOT NULL UNIQUE,
    journal_id uuid UNIQUE REFERENCES platform.journals(id),
    billable_ms bigint NOT NULL CHECK (billable_ms >= 0),
    charge_paise bigint NOT NULL CHECK (charge_paise >= 0),
    calculation_version varchar(32) NOT NULL,
    evidence_digest varchar(128) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Trigger 1: prevent appending lines to a journal created in an earlier committed transaction.
CREATE OR REPLACE FUNCTION platform.prevent_late_ledger_entry()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    j_xid xid8;
    j_currency varchar(8);
BEGIN
    SELECT tx_xid, currency INTO j_xid, j_currency
    FROM platform.journals
    WHERE id = NEW.journal_id;

    IF NOT FOUND THEN
        RAISE EXCEPTION 'Journal % does not exist', NEW.journal_id;
    END IF;
    IF j_xid <> pg_current_xact_id() THEN
        RAISE EXCEPTION 'Cannot append entries to committed journal %', NEW.journal_id;
    END IF;
    IF NEW.currency <> j_currency THEN
        RAISE EXCEPTION 'Ledger entry currency % does not match journal currency %', NEW.currency, j_currency;
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER trg_prevent_late_ledger_entry
    BEFORE INSERT ON platform.ledger_entries
    FOR EACH ROW
    EXECUTE FUNCTION platform.prevent_late_ledger_entry();

-- Trigger 2: deferred constraint validation ensuring >= 2 lines and exact debit == credit equality per journal.
CREATE OR REPLACE FUNCTION platform.enforce_journal_balance()
RETURNS trigger
LANGUAGE plpgsql
AS $$
DECLARE
    target_journal_id uuid;
    line_count integer;
    debit_sum bigint;
    credit_sum bigint;
BEGIN
    target_journal_id := COALESCE(NEW.journal_id, OLD.journal_id);

    SELECT
        count(*),
        COALESCE(SUM(CASE WHEN side = 'DEBIT' THEN amount_paise ELSE 0 END), 0),
        COALESCE(SUM(CASE WHEN side = 'CREDIT' THEN amount_paise ELSE 0 END), 0)
    INTO line_count, debit_sum, credit_sum
    FROM platform.ledger_entries
    WHERE journal_id = target_journal_id;

    IF line_count < 2 THEN
        RAISE EXCEPTION 'Journal % must have at least 2 entries (found %)', target_journal_id, line_count;
    END IF;
    IF debit_sum <= 0 OR debit_sum <> credit_sum THEN
        RAISE EXCEPTION 'Journal % is unbalanced: debit=% credit=%', target_journal_id, debit_sum, credit_sum;
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER trg_enforce_journal_balance
    AFTER INSERT OR UPDATE OR DELETE ON platform.ledger_entries
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW
    EXECUTE FUNCTION platform.enforce_journal_balance();

-- Seed baseline system accounts (INR).
INSERT INTO platform.financial_accounts (id, owner_user_id, code, currency, account_type, normal_side, status) VALUES
    ('81111111-1111-4111-8111-111111111101', NULL, 'PROVIDER_CLEARING', 'INR', 'ASSET', 'DEBIT', 'ACTIVE'),
    ('81111111-1111-4111-8111-111111111102', NULL, 'BANK_CLEARING', 'INR', 'ASSET', 'DEBIT', 'ACTIVE'),
    ('81111111-1111-4111-8111-111111111103', NULL, 'PLATFORM_REVENUE', 'INR', 'INCOME', 'CREDIT', 'ACTIVE'),
    ('81111111-1111-4111-8111-111111111104', NULL, 'TAX_PAYABLE', 'INR', 'LIABILITY', 'CREDIT', 'ACTIVE'),
    ('81111111-1111-4111-8111-111111111105', NULL, 'PAYOUT_IN_TRANSIT', 'INR', 'LIABILITY', 'CREDIT', 'ACTIVE');

INSERT INTO platform.account_balances (account_id, debit_total_paise, credit_total_paise)
SELECT id, 0, 0 FROM platform.financial_accounts;

-- App role can read/insert immutable journals & entries, never UPDATE/DELETE them.
GRANT SELECT, INSERT ON platform.financial_accounts, platform.journals, platform.ledger_entries, platform.session_settlements TO marketplace_app;
GRANT SELECT, INSERT, UPDATE ON platform.account_balances TO marketplace_app;
