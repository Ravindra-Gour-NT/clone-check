-- Existing template names were already unique, so assigning the default version
-- cannot create duplicate name/version pairs.
UPDATE project_templates
SET version = '1.0'
WHERE version IS NULL OR BTRIM(version) = '';

ALTER TABLE project_templates
    ALTER COLUMN version SET DEFAULT '1.0',
    ALTER COLUMN version SET NOT NULL;

ALTER TABLE project_templates
    DROP CONSTRAINT IF EXISTS project_templates_name_key;

CREATE UNIQUE INDEX IF NOT EXISTS uq_project_templates_name_version
    ON project_templates (LOWER(name), version);
