ALTER TABLE evidence
    ADD COLUMN evidence_status VARCHAR(20) NOT NULL DEFAULT 'SUBMITTED';

ALTER TABLE evidence
    ADD CONSTRAINT chk_evidence_status
    CHECK (evidence_status IN ('DRAFT', 'SUBMITTED'));

ALTER TABLE evidence
    ADD COLUMN evidence_point_id BIGINT REFERENCES control_evidence(id);

CREATE INDEX idx_evidence_project_control_status
    ON evidence (project_control_id, evidence_status, uploaded_at DESC);

CREATE INDEX idx_evidence_point_id
    ON evidence (evidence_point_id);
