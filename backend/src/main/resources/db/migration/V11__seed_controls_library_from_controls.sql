-- =====================================================
-- V11: Seed the global controls_library catalog from the MVP-1 controls table
-- =====================================================
-- Project templates (template_controls) and allotted projects (project_controls)
-- reference controls_library, but nothing ever populated it, so every template
-- was saved with 0 controls. This copies each active MVP-1 control into the
-- global catalog (organization_id NULL). Existing tables/rows are not modified.
--
-- * framework = 'SOC2': MVP-1 controls are organised under SOC 2 Trust Services Criteria.
-- * category  = control family name.
-- * Idempotent: rows whose code already exists in controls_library are skipped.

INSERT INTO controls_library (code, name, framework, description, category, policy_id, created_at, updated_at)
SELECT c.control_code,
       LEFT(c.control_statement, 255),
       'SOC2',
       COALESCE(c.control_definition, c.control_statement),
       LEFT(cf.name, 100),
       c.policy_id,
       NOW(),
       NOW()
FROM controls c
JOIN control_families cf ON cf.control_family_id = c.control_family_id
WHERE c.is_active = true
ON CONFLICT (code) DO NOTHING;
