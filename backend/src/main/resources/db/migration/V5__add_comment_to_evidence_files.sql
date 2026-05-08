-- Add comment column for evidence file attachments (used to store per-file comments).
ALTER TABLE evidence_files
    ADD COLUMN IF NOT EXISTS comment TEXT;

