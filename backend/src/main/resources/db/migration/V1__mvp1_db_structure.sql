-- =====================================================
-- MVP1 Schema Bootstrap - Complete Database Structure
-- =====================================================
-- This file consolidates all table definitions with final column structure
-- Created from analysis of migration files and JPA entity definitions

-- =====================================================
-- USERS TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS users (
    user_id BIGSERIAL PRIMARY KEY,
    first_name VARCHAR(100) NOT NULL,
    middle_name VARCHAR(100),
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    role VARCHAR(50) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- =====================================================
-- POLICIES TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS policies (
    policy_id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    version VARCHAR(50),
    description TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    file_path VARCHAR(512),
    created_by BIGINT NOT NULL REFERENCES users(user_id),
    updated_by BIGINT NOT NULL REFERENCES users(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_policies_name_version UNIQUE (name, version)
);

-- =====================================================
-- TRUST SERVICES CRITERIA TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS trust_services_criteria (
    trust_services_criteria_id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT NOT NULL REFERENCES policies(policy_id),
    name VARCHAR(100) NOT NULL,
    description TEXT,
    status VARCHAR(50) NOT NULL,
    created_by BIGINT NOT NULL REFERENCES users(user_id),
    updated_by BIGINT NOT NULL REFERENCES users(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_tsc_policy_name UNIQUE (policy_id, name)
);

-- =====================================================
-- CONTROL FAMILIES TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS control_families (
    control_family_id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT REFERENCES policies(policy_id),
    trust_services_criteria_id BIGINT REFERENCES trust_services_criteria(trust_services_criteria_id),
    name VARCHAR(200) NOT NULL,
    description TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL REFERENCES users(user_id),
    updated_by BIGINT NOT NULL REFERENCES users(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_control_families_policy_name UNIQUE (policy_id, name)
);

-- =====================================================
-- CONTROLS TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS controls (
    control_id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT REFERENCES policies(policy_id),
    trust_services_criteria_id BIGINT REFERENCES trust_services_criteria(trust_services_criteria_id),
    control_family_id BIGINT NOT NULL REFERENCES control_families(control_family_id),
    control_code VARCHAR(50) NOT NULL UNIQUE,
    control_statement TEXT NOT NULL,
    control_definition TEXT,
    control_purpose TEXT,
    key_components TEXT,
    implementation TEXT,
    faq TEXT,
    checklist TEXT,
    pitfalls TEXT,
    evidence_examples TEXT,
    relationship_to_other_controls TEXT,
    is_active BOOLEAN NOT NULL DEFAULT true,
    created_by BIGINT NOT NULL REFERENCES users(user_id),
    updated_by BIGINT NOT NULL REFERENCES users(user_id),
    assigned_to_user_id BIGINT REFERENCES users(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    status VARCHAR(50) NOT NULL,
    status_reason TEXT
);

-- =====================================================
-- CONTROL EVIDENCE TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS control_evidence (
    id BIGSERIAL PRIMARY KEY,
    control_id BIGINT NOT NULL REFERENCES controls(control_id) ON DELETE CASCADE,
    type VARCHAR(20) NOT NULL CHECK (type IN ('PRIMARY', 'SUPPLEMENTARY')),
    description TEXT NOT NULL,
    sort_order INT NOT NULL DEFAULT 0,
    attachment_file_key VARCHAR(512)
);

-- =====================================================
-- EVIDENCE FILES TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS evidence_files (
    id BIGSERIAL PRIMARY KEY,
    control_evidence_id BIGINT NOT NULL REFERENCES control_evidence(id) ON DELETE CASCADE,
    storage_key VARCHAR(512) NOT NULL,
    file_name VARCHAR(255),
    content_type VARCHAR(128),
    comment TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- =====================================================
-- AUDIT LOGS TABLE
-- =====================================================
CREATE TABLE IF NOT EXISTS audit_logs (
    audit_id BIGSERIAL PRIMARY KEY,
    entity_type VARCHAR(255) NOT NULL,
    entity_id BIGINT NOT NULL,
    action VARCHAR(255) NOT NULL,
    reason VARCHAR(255),
    performed_by BIGINT REFERENCES users(user_id),
    performed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    old_name VARCHAR(255),
    new_name VARCHAR(255),
    old_description TEXT,
    new_description TEXT,
    old_status VARCHAR(50),
    new_status VARCHAR(50)
);

-- =====================================================
-- INDEXES FOR PERFORMANCE OPTIMIZATION
-- =====================================================

-- Users indexes
CREATE INDEX IF NOT EXISTS idx_users_email ON users(email);

-- Policies indexes
CREATE INDEX IF NOT EXISTS idx_policies_status ON policies(status);
CREATE INDEX IF NOT EXISTS idx_policies_created_by ON policies(created_by);

-- Trust Services Criteria indexes
CREATE INDEX IF NOT EXISTS idx_trust_services_criteria_policy_id ON trust_services_criteria(policy_id);
CREATE INDEX IF NOT EXISTS idx_trust_services_criteria_status ON trust_services_criteria(status);

-- Control Families indexes
CREATE INDEX IF NOT EXISTS idx_control_families_policy_id ON control_families(policy_id);
CREATE INDEX IF NOT EXISTS idx_control_families_criteria_id ON control_families(trust_services_criteria_id);
CREATE INDEX IF NOT EXISTS idx_control_families_status ON control_families(status);

-- Controls indexes
CREATE INDEX IF NOT EXISTS idx_controls_policy_id ON controls(policy_id);
CREATE INDEX IF NOT EXISTS idx_controls_family_id ON controls(control_family_id);
CREATE INDEX IF NOT EXISTS idx_controls_criteria_id ON controls(trust_services_criteria_id);
CREATE INDEX IF NOT EXISTS idx_controls_status ON controls(status);
CREATE INDEX IF NOT EXISTS idx_controls_is_active ON controls(is_active);
CREATE INDEX IF NOT EXISTS idx_controls_assigned_to ON controls(assigned_to_user_id);
CREATE INDEX IF NOT EXISTS idx_controls_code ON controls(control_code);
CREATE INDEX IF NOT EXISTS idx_controls_policy_status ON controls(policy_id, status);
CREATE INDEX IF NOT EXISTS idx_controls_policy_active ON controls(policy_id, is_active);

-- Control Evidence indexes
CREATE INDEX IF NOT EXISTS idx_control_evidence_control_id ON control_evidence(control_id);
CREATE INDEX IF NOT EXISTS idx_control_evidence_control_type ON control_evidence(control_id, type);

-- Evidence Files indexes
CREATE INDEX IF NOT EXISTS idx_evidence_files_control_evidence_id ON evidence_files(control_evidence_id);
CREATE INDEX IF NOT EXISTS idx_evidence_files_created_at ON evidence_files(created_at);

-- Audit Logs indexes
CREATE INDEX IF NOT EXISTS idx_audit_logs_entity ON audit_logs(entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_audit_logs_performed_by ON audit_logs(performed_by);
CREATE INDEX IF NOT EXISTS idx_audit_logs_performed_at ON audit_logs(performed_at);

-- =====================================================
-- TABLE COMMENTS (Documentation)
-- =====================================================
COMMENT ON TABLE users IS 'Core user authentication and profile information';
COMMENT ON TABLE policies IS 'Security policies and frameworks (SOC2, ISO27001, etc.)';
COMMENT ON TABLE trust_services_criteria IS 'TSC categories within a policy';
COMMENT ON TABLE control_families IS 'Control families grouped under TSC criteria';
COMMENT ON TABLE controls IS 'Individual controls mapped to families and criteria';
COMMENT ON TABLE control_evidence IS 'Evidence points per control (primary and supplementary)';
COMMENT ON TABLE evidence_files IS 'Stored file metadata for evidence attachments (file bytes on disk/cloud storage)';
COMMENT ON TABLE audit_logs IS 'Audit trail for all entity changes';

COMMENT ON COLUMN control_evidence.attachment_file_key IS 'Reserved for PDF attachment: storage key or path (e.g. S3 key)';
COMMENT ON COLUMN evidence_files.storage_key IS 'Path (uploads/evidence/...) or Cloud Storage object key';
COMMENT ON COLUMN evidence_files.comment IS 'Per-file comments and notes';
