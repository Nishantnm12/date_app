-- Administration RBAC core: roles, permissions, role_permissions, and user_roles.
CREATE TABLE platform.roles (
    id uuid PRIMARY KEY,
    code varchar(64) NOT NULL UNIQUE,
    description varchar(255) NOT NULL,
    staff_role boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.permissions (
    id uuid PRIMARY KEY,
    code varchar(64) NOT NULL UNIQUE,
    description varchar(255) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE platform.role_permissions (
    role_id uuid NOT NULL REFERENCES platform.roles(id),
    permission_id uuid NOT NULL REFERENCES platform.permissions(id),
    PRIMARY KEY (role_id, permission_id)
);

CREATE TABLE platform.user_roles (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL REFERENCES platform.users(id),
    role_id uuid NOT NULL REFERENCES platform.roles(id),
    granted_by uuid REFERENCES platform.users(id),
    reason varchar(255) NOT NULL CHECK (length(trim(reason)) > 0),
    created_at timestamptz NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (user_id, role_id)
);

CREATE INDEX idx_user_roles_user ON platform.user_roles (user_id);

INSERT INTO platform.roles (id, code, description, staff_role) VALUES
    ('22222222-2222-4222-8222-222222222001', 'CUSTOMER', 'Marketplace customer', false),
    ('22222222-2222-4222-8222-222222222002', 'LISTENER_APPLICANT', 'Listener onboarding applicant', false),
    ('22222222-2222-4222-8222-222222222003', 'LISTENER', 'Approved marketplace listener', false),
    ('22222222-2222-4222-8222-222222222004', 'MODERATOR', 'Safety and moderation staff', true),
    ('22222222-2222-4222-8222-222222222005', 'FINANCE_OPERATOR', 'Finance and reconciliation staff', true),
    ('22222222-2222-4222-8222-222222222006', 'ADMIN', 'Operations administrator', true),
    ('22222222-2222-4222-8222-222222222007', 'SUPER_ADMIN', 'Super administrator', true);

INSERT INTO platform.permissions (id, code, description) VALUES
    ('33333333-3333-4333-8333-333333333001', 'user.read', 'Read non-sensitive user profiles'),
    ('33333333-3333-4333-8333-333333333002', 'user.phone.read', 'Search users by phone number'),
    ('33333333-3333-4333-8333-333333333003', 'rbac.manage', 'Grant and revoke staff roles'),
    ('33333333-3333-4333-8333-333333333004', 'listener.review', 'Review listener applications and profiles'),
    ('33333333-3333-4333-8333-333333333005', 'verification.read', 'Read minimal KYC verification status'),
    ('33333333-3333-4333-8333-333333333006', 'training.manage', 'Manage training modules and assessments'),
    ('33333333-3333-4333-8333-333333333007', 'listener.rate.manage', 'Manage listener rate configurations'),
    ('33333333-3333-4333-8333-333333333008', 'availability.manage', 'Manage listener availability actions'),
    ('33333333-3333-4333-8333-333333333009', 'safety.enforce', 'Enforce warnings, suspensions, and bans'),
    ('33333333-3333-4333-8333-333333333010', 'moderation.read', 'Read moderation reports and cases'),
    ('33333333-3333-4333-8333-333333333011', 'moderation.manage', 'Assign and resolve moderation cases'),
    ('33333333-3333-4333-8333-333333333012', 'appeal.review', 'Review moderation appeals'),
    ('33333333-3333-4333-8333-333333333013', 'safety.escalate', 'Escalate safety cases'),
    ('33333333-3333-4333-8333-333333333014', 'finance.reconcile', 'Run and resolve reconciliations'),
    ('33333333-3333-4333-8333-333333333015', 'refund.review', 'Review refund requests'),
    ('33333333-3333-4333-8333-333333333016', 'refund.execute', 'Execute approved refunds'),
    ('33333333-3333-4333-8333-333333333017', 'payout.review', 'Review listener payout requests'),
    ('33333333-3333-4333-8333-333333333018', 'payout.hold', 'Place and release payout holds'),
    ('33333333-3333-4333-8333-333333333019', 'referral.review', 'Review listener referral eligibility'),
    ('33333333-3333-4333-8333-333333333020', 'support.manage', 'Manage support tickets'),
    ('33333333-3333-4333-8333-333333333021', 'analytics.read', 'Read allowlisted aggregate analytics'),
    ('33333333-3333-4333-8333-333333333022', 'audit.read', 'Read immutable admin audit records');

-- MODERATOR permissions
INSERT INTO platform.role_permissions (role_id, permission_id)
SELECT '22222222-2222-4222-8222-222222222004', id FROM platform.permissions
WHERE code IN ('user.read', 'listener.review', 'verification.read', 'safety.enforce', 'moderation.read', 'moderation.manage', 'appeal.review', 'safety.escalate');

-- FINANCE_OPERATOR permissions
INSERT INTO platform.role_permissions (role_id, permission_id)
SELECT '22222222-2222-4222-8222-222222222005', id FROM platform.permissions
WHERE code IN ('user.read', 'finance.reconcile', 'refund.review', 'refund.execute', 'payout.review', 'payout.hold');

-- ADMIN permissions (no implicit finance or rbac.manage)
INSERT INTO platform.role_permissions (role_id, permission_id)
SELECT '22222222-2222-4222-8222-222222222006', id FROM platform.permissions
WHERE code IN ('user.read', 'listener.review', 'training.manage', 'listener.rate.manage', 'availability.manage', 'support.manage', 'analytics.read', 'referral.review');

-- SUPER_ADMIN permissions (rbac.manage + user/audit/ops; no audit mutation)
INSERT INTO platform.role_permissions (role_id, permission_id)
SELECT '22222222-2222-4222-8222-222222222007', id FROM platform.permissions
WHERE code IN ('user.read', 'user.phone.read', 'rbac.manage', 'audit.read', 'analytics.read');

GRANT SELECT ON platform.roles, platform.permissions, platform.role_permissions TO marketplace_app;
GRANT SELECT, INSERT, DELETE ON platform.user_roles TO marketplace_app;
