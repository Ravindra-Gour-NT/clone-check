-- =====================================================
-- V14: Optimistic locking for project_controls (edge case #30)
-- =====================================================
-- Two reviewers acting on the same control at the same time must not silently
-- overwrite each other. JPA @Version increments this column on every update and
-- rejects a stale write (HTTP 409). Additive only: existing rows start at 0.
-- (V12 in the shared DB is align_project_control_library_columns, V13 is the
-- project template description.)

ALTER TABLE project_controls ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
