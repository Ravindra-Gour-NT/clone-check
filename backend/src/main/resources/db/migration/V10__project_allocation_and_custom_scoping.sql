-- V10: Project Allocation, Custom Projects, Policies and Controls Scoping

-- 1. Support custom Org Projects (make template_id nullable)
ALTER TABLE projects ALTER COLUMN template_id DROP NOT NULL;
ALTER TABLE projects ADD COLUMN IF NOT EXISTS description TEXT;
ALTER TABLE projects ADD COLUMN IF NOT EXISTS target_framework VARCHAR(100);

-- 2. Support custom Org Policies (isolate custom policies per organization)
ALTER TABLE policies ADD COLUMN IF NOT EXISTS organization_id BIGINT REFERENCES organizations(id) ON DELETE CASCADE;
CREATE INDEX IF NOT EXISTS idx_policies_organization_id ON policies(organization_id);

-- 3. Support custom Org Controls (isolate custom controls per organization)
ALTER TABLE controls_library ADD COLUMN IF NOT EXISTS organization_id BIGINT REFERENCES organizations(id) ON DELETE CASCADE;
CREATE INDEX IF NOT EXISTS idx_controls_library_organization_id ON controls_library(organization_id);

-- 4. Enable Policy Coverage calculation for controls
ALTER TABLE controls_library ADD COLUMN IF NOT EXISTS policy_id BIGINT REFERENCES policies(policy_id) ON DELETE SET NULL;
ALTER TABLE project_controls ADD COLUMN IF NOT EXISTS policy_id BIGINT REFERENCES policies(policy_id) ON DELETE SET NULL;
CREATE INDEX IF NOT EXISTS idx_project_controls_policy_id ON project_controls(policy_id);

-- 5. Control priority and audit scheduling
ALTER TABLE project_controls ADD COLUMN IF NOT EXISTS due_date DATE;
ALTER TABLE project_controls ADD COLUMN IF NOT EXISTS priority VARCHAR(20) DEFAULT 'MEDIUM';
