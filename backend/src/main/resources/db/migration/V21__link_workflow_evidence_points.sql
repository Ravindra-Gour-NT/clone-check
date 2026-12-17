ALTER TABLE evidence
    ADD COLUMN IF NOT EXISTS evidence_point_id BIGINT REFERENCES control_evidence(id);

CREATE INDEX IF NOT EXISTS idx_evidence_point_id
    ON evidence (evidence_point_id);
