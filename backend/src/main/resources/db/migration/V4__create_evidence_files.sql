



-- Separate table for evidence file storage; one or more files per evidence point.
CREATE TABLE IF NOT EXISTS evidence_files (
    id                  BIGSERIAL PRIMARY KEY,
    control_evidence_id BIGINT NOT NULL REFERENCES control_evidence(id) ON DELETE CASCADE,
    storage_key         VARCHAR(512) NOT NULL,
    file_name           VARCHAR(255),
    content_type        VARCHAR(128),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_evidence_files_control_evidence_id ON evidence_files(control_evidence_id);

COMMENT ON TABLE evidence_files IS 'Stored file metadata for evidence attachments; file bytes are on disk or Supabase Storage.';
COMMENT ON COLUMN evidence_files.storage_key IS 'Path (uploads/evidence/...) or Supabase Storage object key.';
