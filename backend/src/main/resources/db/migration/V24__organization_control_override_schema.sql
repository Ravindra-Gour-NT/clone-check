ALTER TABLE controls
    ADD COLUMN IF NOT EXISTS organization_id BIGINT REFERENCES organizations(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN IF NOT EXISTS source_control_id BIGINT REFERENCES controls(control_id) ON DELETE SET NULL;

UPDATE controls c
SET organization_id = u.organization_id
FROM users u
WHERE u.user_id = c.created_by
  AND u.organization_id IS NOT NULL
  AND c.organization_id IS NULL;

ALTER TABLE controls
    DROP CONSTRAINT IF EXISTS controls_control_code_key;

CREATE UNIQUE INDEX IF NOT EXISTS uq_controls_catalog_code
    ON controls(control_code)
    WHERE organization_id IS NULL AND source_control_id IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_controls_organization_catalog_code
    ON controls(organization_id, control_code)
    WHERE organization_id IS NOT NULL AND source_control_id IS NULL;

CREATE UNIQUE INDEX IF NOT EXISTS uq_controls_organization_source
    ON controls(organization_id, source_control_id)
    WHERE organization_id IS NOT NULL AND source_control_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_controls_organization_id
    ON controls(organization_id);

ALTER TABLE control_evidence
    ADD COLUMN IF NOT EXISTS source_evidence_id BIGINT
        REFERENCES control_evidence(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_control_evidence_source_evidence_id
    ON control_evidence(source_evidence_id);
