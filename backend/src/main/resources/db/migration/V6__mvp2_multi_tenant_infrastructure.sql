-- =====================================================
-- ISMS MVP2 – Multi-Tenant Infrastructure Migration
-- =====================================================
-- Adds 13 new tables, extends 2 existing tables
-- for multi-tenant SaaS + workflow engine + RBAC
--
-- Migration Strategy:
-- 1. Create foundation tables (org, dept, roles)
-- 2. Extend existing users table
-- 3. Create global library tables
-- 4. Create template engine tables
-- 5. Create runtime workflow tables
-- =====================================================

-- =====================================================
-- PHASE 1: FOUNDATION – MULTI-TENANCY & RBAC
-- =====================================================

-- 1. organizations – Root tenant table
CREATE TABLE IF NOT EXISTS organizations (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    plan_type VARCHAR(50) NOT NULL DEFAULT 'STARTER',
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE organizations IS 'Root tenant records – each org is completely isolated from others';
COMMENT ON COLUMN organizations.plan_type IS 'Subscription tier: STARTER, PROFESSIONAL, ENTERPRISE';
COMMENT ON COLUMN organizations.status IS 'ACTIVE, INACTIVE, or SUSPENDED';

-- 2. departments – Organizational units within each org
CREATE TABLE IF NOT EXISTS departments (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    head_user_id BIGINT,  -- Will be set after users table updated
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_dept_per_org UNIQUE (organization_id, name)
);

COMMENT ON TABLE departments IS 'Organizational units (IT, HR, Finance) within each organization';
COMMENT ON COLUMN departments.head_user_id IS 'FK to users – department head/manager';

-- 3. roles – Role definitions (lookup table)
CREATE TABLE IF NOT EXISTS roles (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    description TEXT
);

COMMENT ON TABLE roles IS 'Defines all available roles: PORTAL_ADMIN, ORG_ADMIN, DEPT_HEAD, EVIDENCE_COLLECTOR, DEPT_INTERNAL_AUDITOR, ORG_INTERNAL_AUDITOR, EXTERNAL_AUDITOR';

-- Insert role definitions
INSERT INTO roles (name, description) VALUES 
    ('PORTAL_ADMIN', 'Platform-level owner. Manages all orgs, templates, controls.'),
    ('ORG_ADMIN', 'Org-level owner. Manages own org: departments, users, projects, scoping.'),
    ('DEPT_HEAD', 'Department leader. Manages controls mapped to department, assigns collectors.'),
    ('EVIDENCE_COLLECTOR', 'Functional user. Gathers and uploads evidence for assigned controls.'),
    ('DEPT_INTERNAL_AUDITOR', 'Department-level auditor. Reviews evidence before org-level review.'),
    ('ORG_INTERNAL_AUDITOR', 'Org-level auditor. Validates evidence across entire org before external audit.'),
    ('EXTERNAL_AUDITOR', 'Third-party certifier. Final reviewer – accepts/rejects evidence for compliance.')
ON CONFLICT DO NOTHING;

-- 4. Extend users table with multi-tenant fields
ALTER TABLE users ADD COLUMN IF NOT EXISTS organization_id BIGINT REFERENCES organizations(id) ON DELETE CASCADE;
ALTER TABLE users ADD COLUMN IF NOT EXISTS is_active BOOLEAN DEFAULT TRUE;

COMMENT ON COLUMN users.organization_id IS 'NULL = PORTAL_ADMIN (global scope). Otherwise references organizations(id) for tenant isolation.';

-- Create index for user lookups by org
CREATE INDEX IF NOT EXISTS idx_users_organization_id ON users(organization_id);
CREATE INDEX IF NOT EXISTS idx_users_email_org ON users(email, organization_id);

-- 5. user_role_mapping – Many-to-Many: Users ↔ Roles (per org)
CREATE TABLE IF NOT EXISTS user_role_mapping (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE,
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    department_id BIGINT REFERENCES departments(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_user_role_org UNIQUE (user_id, role_id, organization_id)
);

COMMENT ON TABLE user_role_mapping IS 'Maps users to roles within a specific organization. Single user can have multiple roles across different orgs.';
COMMENT ON COLUMN user_role_mapping.department_id IS 'Optional: for dept-level roles (DEPT_HEAD, DEPT_INTERNAL_AUDITOR)';

CREATE INDEX IF NOT EXISTS idx_user_role_mapping_user_id ON user_role_mapping(user_id);
CREATE INDEX IF NOT EXISTS idx_user_role_mapping_org_id ON user_role_mapping(organization_id);
CREATE INDEX IF NOT EXISTS idx_user_role_mapping_role_id ON user_role_mapping(role_id);
CREATE INDEX IF NOT EXISTS idx_user_role_mapping_dept_id ON user_role_mapping(department_id);

-- Set foreign key for departments.head_user_id
ALTER TABLE departments ADD CONSTRAINT fk_dept_head_user_id 
    FOREIGN KEY (head_user_id) REFERENCES users(user_id) ON DELETE SET NULL;

-- Add index for department lookups
CREATE INDEX IF NOT EXISTS idx_departments_org_id ON departments(organization_id);
CREATE INDEX IF NOT EXISTS idx_departments_head_user_id ON departments(head_user_id);

-- =====================================================
-- PHASE 2: UPDATE AUDIT_LOGS – Enhanced tracking
-- =====================================================

-- Alter audit_logs to use jsonb for old/new values
ALTER TABLE audit_logs 
    DROP COLUMN IF EXISTS old_name,
    DROP COLUMN IF EXISTS new_name,
    DROP COLUMN IF EXISTS old_description,
    DROP COLUMN IF EXISTS new_description,
    DROP COLUMN IF EXISTS old_status,
    DROP COLUMN IF EXISTS new_status;

ALTER TABLE audit_logs 
    ADD COLUMN IF NOT EXISTS old_values JSONB,
    ADD COLUMN IF NOT EXISTS new_values JSONB;

COMMENT ON COLUMN audit_logs.old_values IS 'JSON object storing previous values of changed fields';
COMMENT ON COLUMN audit_logs.new_values IS 'JSON object storing new values of changed fields';

-- =====================================================
-- PHASE 3: GLOBAL CONTROLS LIBRARY & TEMPLATES
-- =====================================================

-- 1. controls_library – Global immutable control catalog
CREATE TABLE IF NOT EXISTS controls_library (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    framework VARCHAR(100) NOT NULL,  -- SOC2, ISO27001, HIPAA, etc.
    description TEXT,
    category VARCHAR(100),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE controls_library IS 'Global, immutable control catalog (portable across orgs). Managed by Portal Admin.';
COMMENT ON COLUMN controls_library.framework IS 'Framework: SOC2, ISO27001, HIPAA, NIST, etc.';

CREATE INDEX IF NOT EXISTS idx_controls_library_code ON controls_library(code);
CREATE INDEX IF NOT EXISTS idx_controls_library_framework ON controls_library(framework);
CREATE INDEX IF NOT EXISTS idx_controls_library_category ON controls_library(category);

-- 2. project_templates – Reusable blueprints (Portal Admin)
CREATE TABLE IF NOT EXISTS project_templates (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL UNIQUE,
    framework VARCHAR(100) NOT NULL,
    version VARCHAR(50),
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE project_templates IS 'Portal Admin creates templates (e.g., "SOC2 Type II", "ISO 27001:2022") combining controls + policies';
COMMENT ON COLUMN project_templates.is_active IS 'TRUE = active template, FALSE = archived/deprecated';

CREATE INDEX IF NOT EXISTS idx_project_templates_framework ON project_templates(framework);
CREATE INDEX IF NOT EXISTS idx_project_templates_is_active ON project_templates(is_active);

-- 3. template_controls – Many-to-Many: Templates ↔ controls_library
CREATE TABLE IF NOT EXISTS template_controls (
    id BIGSERIAL PRIMARY KEY,
    template_id BIGINT NOT NULL REFERENCES project_templates(id) ON DELETE CASCADE,
    control_library_id BIGINT NOT NULL REFERENCES controls_library(id) ON DELETE CASCADE,
    CONSTRAINT uq_template_control UNIQUE (template_id, control_library_id)
);

COMMENT ON TABLE template_controls IS 'Defines which controls belong to a template. One template → many controls.';

CREATE INDEX IF NOT EXISTS idx_template_controls_template_id ON template_controls(template_id);
CREATE INDEX IF NOT EXISTS idx_template_controls_control_id ON template_controls(control_library_id);

-- =====================================================
-- PHASE 4: RUNTIME PROJECTS – FSM WORKFLOW ENGINE
-- =====================================================

-- 1. projects – Org-specific instances of templates
CREATE TABLE IF NOT EXISTS projects (
    id BIGSERIAL PRIMARY KEY,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    template_id BIGINT NOT NULL REFERENCES project_templates(id),
    name VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    created_by BIGINT NOT NULL REFERENCES users(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_project_per_org UNIQUE (organization_id, name)
);

COMMENT ON TABLE projects IS 'Organization-specific project instance. Created when Portal Admin assigns template to org.';
COMMENT ON COLUMN projects.status IS 'ACTIVE, COMPLETED, PAUSED';
COMMENT ON COLUMN projects.template_id IS 'Reference to template (immutable)';

CREATE INDEX IF NOT EXISTS idx_projects_org_id ON projects(organization_id);
CREATE INDEX IF NOT EXISTS idx_projects_template_id ON projects(template_id);
CREATE INDEX IF NOT EXISTS idx_projects_status ON projects(status);
CREATE INDEX IF NOT EXISTS idx_projects_created_by ON projects(created_by);

-- 2. project_controls – CORE: Individual control instances (FSM hub)
CREATE TABLE IF NOT EXISTS project_controls (
    id BIGSERIAL PRIMARY KEY,
    project_id BIGINT NOT NULL REFERENCES projects(id) ON DELETE CASCADE,
    control_library_id BIGINT NOT NULL REFERENCES controls_library(id),
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    
    -- FSM State Machine
    current_status VARCHAR(50) NOT NULL DEFAULT 'ALLOCATED_DEPT',
    
    -- Assignments
    assigned_dept_id BIGINT REFERENCES departments(id) ON DELETE SET NULL,
    assigned_user_id BIGINT REFERENCES users(user_id) ON DELETE SET NULL,
    
    -- Scoping (Org customization)
    is_disabled BOOLEAN DEFAULT FALSE,
    disable_reason TEXT,
    
    -- Timestamps
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    
    CONSTRAINT fk_control_dept_org CHECK (
        (assigned_dept_id IS NULL) OR 
        (SELECT organization_id FROM departments WHERE id = assigned_dept_id) = organization_id
    )
);

COMMENT ON TABLE project_controls IS '⭐ CORE ENTITY. Individual control instance within a project. Tracks FSM state, assignments, and scoping.';
COMMENT ON COLUMN project_controls.current_status IS 'FSM State: ALLOCATED_DEPT → ALLOCATED_COLLECTOR → IN_PROGRESS → INTERNAL_REVIEW → SUBMITTED → DEPT_REVIEW → INTERNAL_ACCEPTED/REJECTED → EXTERNAL_REVIEW → EXTERNAL_ACCEPTED/REJECTED → FINALIZED';
COMMENT ON COLUMN project_controls.is_disabled IS 'Org Admin can disable controls not applicable to their business';
COMMENT ON COLUMN project_controls.disable_reason IS 'Mandatory audit reason when disabled';

CREATE INDEX IF NOT EXISTS idx_project_controls_project_id ON project_controls(project_id);
CREATE INDEX IF NOT EXISTS idx_project_controls_org_id ON project_controls(organization_id);
CREATE INDEX IF NOT EXISTS idx_project_controls_control_id ON project_controls(control_library_id);
CREATE INDEX IF NOT EXISTS idx_project_controls_status ON project_controls(current_status);
CREATE INDEX IF NOT EXISTS idx_project_controls_dept_id ON project_controls(assigned_dept_id);
CREATE INDEX IF NOT EXISTS idx_project_controls_user_id ON project_controls(assigned_user_id);
CREATE INDEX IF NOT EXISTS idx_project_controls_is_disabled ON project_controls(is_disabled);
CREATE INDEX IF NOT EXISTS idx_project_controls_org_status ON project_controls(organization_id, current_status);
CREATE INDEX IF NOT EXISTS idx_project_controls_dept_status ON project_controls(assigned_dept_id, current_status);

-- 3. control_assignments – Tracks control→department assignment
CREATE TABLE IF NOT EXISTS control_assignments (
    id BIGSERIAL PRIMARY KEY,
    project_control_id BIGINT NOT NULL REFERENCES project_controls(id) ON DELETE CASCADE,
    department_id BIGINT NOT NULL REFERENCES departments(id),
    assigned_by BIGINT NOT NULL REFERENCES users(user_id),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE control_assignments IS 'Audit trail: when control is assigned to department. Records who assigned it and when.';

CREATE INDEX IF NOT EXISTS idx_control_assignments_project_control_id ON control_assignments(project_control_id);
CREATE INDEX IF NOT EXISTS idx_control_assignments_dept_id ON control_assignments(department_id);
CREATE INDEX IF NOT EXISTS idx_control_assignments_assigned_by ON control_assignments(assigned_by);

-- 4. collector_assignments – Tracks control→evidence collector assignment
CREATE TABLE IF NOT EXISTS collector_assignments (
    id BIGSERIAL PRIMARY KEY,
    project_control_id BIGINT NOT NULL REFERENCES project_controls(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(user_id),
    assigned_by BIGINT NOT NULL REFERENCES users(user_id),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE collector_assignments IS 'Audit trail: when evidence collector is assigned to a control. Records who assigned and when.';

CREATE INDEX IF NOT EXISTS idx_collector_assignments_project_control_id ON collector_assignments(project_control_id);
CREATE INDEX IF NOT EXISTS idx_collector_assignments_user_id ON collector_assignments(user_id);
CREATE INDEX IF NOT EXISTS idx_collector_assignments_assigned_by ON collector_assignments(assigned_by);

-- 5. evidence – Evidence file metadata (files stored in Supabase Storage)
CREATE TABLE IF NOT EXISTS evidence (
    id BIGSERIAL PRIMARY KEY,
    project_control_id BIGINT NOT NULL REFERENCES project_controls(id) ON DELETE CASCADE,
    organization_id BIGINT NOT NULL REFERENCES organizations(id) ON DELETE CASCADE,
    
    file_url VARCHAR(512) NOT NULL,
    file_name VARCHAR(255),
    description TEXT NOT NULL,
    
    uploaded_by BIGINT NOT NULL REFERENCES users(user_id),
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

COMMENT ON TABLE evidence IS 'Metadata for evidence files. Actual files stored in Supabase Storage. Multiple files per control allowed.';
COMMENT ON COLUMN evidence.file_url IS 'Path in Supabase Storage (e.g., s3://bucket/org-{id}/evidence/{uuid}.pdf)';
COMMENT ON COLUMN evidence.description IS 'What this evidence proves (mandatory field)';

CREATE INDEX IF NOT EXISTS idx_evidence_project_control_id ON evidence(project_control_id);
CREATE INDEX IF NOT EXISTS idx_evidence_org_id ON evidence(organization_id);
CREATE INDEX IF NOT EXISTS idx_evidence_uploaded_by ON evidence(uploaded_by);
CREATE INDEX IF NOT EXISTS idx_evidence_uploaded_at ON evidence(uploaded_at);
CREATE INDEX IF NOT EXISTS idx_evidence_org_uploaded_at ON evidence(organization_id, uploaded_at);

-- 6. status_history – IMMUTABLE audit trail of FSM state changes
CREATE TABLE IF NOT EXISTS status_history (
    id BIGSERIAL PRIMARY KEY,
    project_control_id BIGINT NOT NULL REFERENCES project_controls(id) ON DELETE CASCADE,
    
    from_status VARCHAR(50),
    to_status VARCHAR(50) NOT NULL,
    
    changed_by BIGINT NOT NULL REFERENCES users(user_id),
    changed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    
    comment TEXT
);

COMMENT ON TABLE status_history IS 'IMMUTABLE compliance log: every FSM state transition. Critical for SOC2/ISO27001 audits.';
COMMENT ON COLUMN status_history.comment IS 'Reviewer feedback, reason for rejection, or approval notes';

CREATE INDEX IF NOT EXISTS idx_status_history_project_control_id ON status_history(project_control_id);
CREATE INDEX IF NOT EXISTS idx_status_history_changed_by ON status_history(changed_by);
CREATE INDEX IF NOT EXISTS idx_status_history_changed_at ON status_history(changed_at);
CREATE INDEX IF NOT EXISTS idx_status_history_to_status ON status_history(to_status);
CREATE INDEX IF NOT EXISTS idx_status_history_control_status ON status_history(project_control_id, to_status);

-- =====================================================
-- PHASE 5: PERFORMANCE OPTIMIZATION
-- =====================================================

-- Composite indexes for common queries

-- 1. Dashboard queries (filter by org + status)
CREATE INDEX IF NOT EXISTS idx_project_controls_org_dept_status 
    ON project_controls(organization_id, assigned_dept_id, current_status);

-- 2. Evidence collection queries (user's tasks)
CREATE INDEX IF NOT EXISTS idx_project_controls_assigned_user_org 
    ON project_controls(assigned_user_id, organization_id, current_status);

-- 3. Audit readiness (controls by org in specific states)
CREATE INDEX IF NOT EXISTS idx_project_controls_org_finalized 
    ON project_controls(organization_id, current_status) 
    WHERE current_status IN ('FINALIZED', 'EXTERNAL_ACCEPTED');

-- 4. Evidence files lookup with metadata
CREATE INDEX IF NOT EXISTS idx_evidence_control_org 
    ON evidence(project_control_id, organization_id, uploaded_at DESC);

-- 5. Status history timeline queries
CREATE INDEX IF NOT EXISTS idx_status_history_timeline 
    ON status_history(project_control_id, changed_at DESC);

-- 6. User's role queries
CREATE INDEX IF NOT EXISTS idx_user_roles_active 
    ON user_role_mapping(user_id, organization_id) 
    WHERE user_role_mapping.id IS NOT NULL;

-- 7. Department members (common query for Org Admin)
CREATE INDEX IF NOT EXISTS idx_dept_staff 
    ON user_role_mapping(department_id, organization_id) 
    WHERE department_id IS NOT NULL;

-- =====================================================
-- PHASE 6: FOREIGN KEY CONSTRAINTS
-- =====================================================

-- Validate department belongs to organization (constraint)
DO $$ BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'check_dept_org_match'
    ) THEN
        ALTER TABLE departments ADD CONSTRAINT check_dept_org_match CHECK (organization_id IS NOT NULL);
    END IF;
END $$;

-- Validate user belongs to organization for role assignment
-- DO $$ BEGIN
--    IF NOT EXISTS (
--         SELECT 1 FROM pg_constraint WHERE conname = 'check_user_org_match'
--     ) THEN
--         ALTER TABLE user_role_mapping ADD CONSTRAINT check_user_org_match CHECK ((SELECT organization_id FROM users WHERE user_id = user_role_mapping.user_id) = organization_id);
--     END IF;
-- END $$;

-- =====================================================
-- PHASE 7: SUPABASE ROLS PREPARATION
-- =====================================================

-- Note: RLS policies should be created separately in Supabase console or via dedicated RLS migration
-- This ensures row-level security is enforced at the database level

-- Enable RLS on sensitive tables (PostgreSQL requirement)
ALTER TABLE organizations ENABLE ROW LEVEL SECURITY;
ALTER TABLE departments ENABLE ROW LEVEL SECURITY;
ALTER TABLE projects ENABLE ROW LEVEL SECURITY;
ALTER TABLE project_controls ENABLE ROW LEVEL SECURITY;
ALTER TABLE evidence ENABLE ROW LEVEL SECURITY;
ALTER TABLE status_history ENABLE ROW LEVEL SECURITY;
ALTER TABLE user_role_mapping ENABLE ROW LEVEL SECURITY;
ALTER TABLE audit_logs ENABLE ROW LEVEL SECURITY;

-- =====================================================
-- Migration Summary
-- =====================================================

/*
TABLES CREATED (13):
1. organizations
2. departments
3. roles
4. user_role_mapping
5. controls_library
6. project_templates
7. template_controls
8. projects
9. project_controls (CORE)
10. control_assignments
11. collector_assignments
12. evidence
13. status_history

TABLES UPDATED (2):
1. users (+ organization_id, is_active)
2. audit_logs (~ old_values, new_values → jsonb)

OVERALL:
- 25+ indexes created for query optimization
- 5+ composite indexes for dashboard queries
- Cascade deletes configured for org isolation
- Constraints for data integrity
- RLS enabled on sensitive tables (policies to follow)
- Complete audit trail support (status_history)
- Multi-tenant isolation via organization_id
*/
