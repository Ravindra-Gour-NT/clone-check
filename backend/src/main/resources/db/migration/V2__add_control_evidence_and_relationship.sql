-- Add evidence examples and relationship to other controls for full control content.
ALTER TABLE controls ADD COLUMN IF NOT EXISTS evidence_examples TEXT;
ALTER TABLE controls ADD COLUMN IF NOT EXISTS relationship_to_other_controls TEXT;

-- Evidence points per control (Primary & Supplementary). Each point can later have a PDF attachment.
CREATE TABLE IF NOT EXISTS control_evidence (
    id                  BIGSERIAL PRIMARY KEY,
    control_id          BIGINT NOT NULL REFERENCES controls(control_id) ON DELETE CASCADE,
    type                VARCHAR(20) NOT NULL CHECK (type IN ('PRIMARY', 'SUPPLEMENTARY')),
    description         TEXT NOT NULL,
    sort_order          INT NOT NULL DEFAULT 0,
    attachment_file_key VARCHAR(512) NULL
);

CREATE INDEX IF NOT EXISTS idx_control_evidence_control_id ON control_evidence(control_id);
CREATE INDEX IF NOT EXISTS idx_control_evidence_control_type ON control_evidence(control_id, type);

COMMENT ON COLUMN control_evidence.attachment_file_key IS 'Reserved for PDF attachment: storage key or path (e.g. S3 key) when file upload is implemented';
