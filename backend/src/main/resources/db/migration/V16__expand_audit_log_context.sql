ALTER TABLE audit_logs
    ADD COLUMN IF NOT EXISTS organization_id BIGINT;

ALTER TABLE audit_logs
    ALTER COLUMN reason TYPE TEXT;

CREATE INDEX IF NOT EXISTS idx_audit_logs_organization_performed_at
    ON audit_logs(organization_id, performed_at);
