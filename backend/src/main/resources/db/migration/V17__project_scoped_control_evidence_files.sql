CREATE TABLE IF NOT EXISTS project_control_evidence_files (
    id BIGSERIAL PRIMARY KEY,
    project_control_id BIGINT NOT NULL REFERENCES project_controls(id) ON DELETE CASCADE,
    control_evidence_id BIGINT NOT NULL REFERENCES control_evidence(id) ON DELETE CASCADE,
    storage_key VARCHAR(512) NOT NULL,
    file_name VARCHAR(255),
    content_type VARCHAR(128),
    comment TEXT,
    uploaded_by BIGINT NOT NULL REFERENCES users(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_project_control_evidence_files_scope
    ON project_control_evidence_files(project_control_id, control_evidence_id, created_at DESC);
